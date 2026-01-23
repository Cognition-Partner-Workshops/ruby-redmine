# frozen_string_literal: true

module Integration
  module TimelogControllerConcern
    extend ActiveSupport::Concern

    included do
      before_action :set_correlation_id
      around_action :with_facade_routing, only: [:index, :show, :create, :update, :destroy]
    end

    private

    def set_correlation_id
      Thread.current[:correlation_id] ||= request.headers['X-Correlation-ID'] || SecureRandom.uuid
      Thread.current[:request_id] ||= request.request_id
    end

    def with_facade_routing(&)
      return yield unless spring_boot_integration_enabled?

      facade = TimeEntryFacade.instance
      context = build_routing_context

      case action_name
      when 'index'
        handle_index_with_facade(facade, context, &)
      when 'show'
        handle_show_with_facade(facade, context, &)
      when 'create'
        handle_create_with_facade(facade, context, &)
      when 'update'
        handle_update_with_facade(facade, context, &)
      when 'destroy'
        handle_destroy_with_facade(facade, context, &)
      else
        yield
      end
    end

    def spring_boot_integration_enabled?
      ENV['ENABLE_SPRING_BOOT_INTEGRATION'] == 'true' ||
        FeatureFlagService.instance.enabled?(:routing_time_entries, context: build_routing_context)
    end

    def build_routing_context
      {
        user_id: User.current&.id,
        tenant_id: extract_tenant_id,
        project_id: @project&.id,
        request_id: Thread.current[:request_id],
        correlation_id: Thread.current[:correlation_id]
      }
    end

    def extract_tenant_id
      return nil unless User.current

      if User.current.respond_to?(:tenant_id)
        User.current.tenant_id
      elsif User.current.respond_to?(:custom_field_value)
        User.current.custom_field_value('tenant_id')
      end
    end

    def handle_index_with_facade(facade, _context, &)
      result = facade.list(user: User.current, project: @project, params: request.query_parameters)

      if result.delegate_to_controller?
        yield
      elsif result.from_spring? && result.success?
        respond_to do |format|
          format.api { render json: result.data, status: :ok }
          format.html(&)
        end
      elsif result.from_spring? && result.failure?
        log_spring_failure(result)
        yield
      else
        yield
      end
    end

    def handle_show_with_facade(facade, _context, &)
      result = facade.show(id: params[:id], user: User.current)

      if result.delegate_to_controller?
        yield
      elsif result.from_spring? && result.success?
        respond_to do |format|
          format.api { render json: result.data, status: :ok }
          format.html(&)
        end
      elsif result.from_spring? && result.failure?
        handle_spring_error(result, &)
      else
        yield
      end
    end

    def handle_create_with_facade(facade, _context, &)
      result = facade.create(
        attributes: params[:time_entry]&.to_unsafe_h || {},
        user: User.current,
        project: @project,
        issue: @issue
      )

      if result.delegate_to_controller?
        yield
      elsif result.from_spring? && result.success?
        respond_to do |format|
          format.api do
            render json: result.data, status: :created,
                   location: time_entry_url(result.data.dig(:time_entry, :id))
          end
          format.html(&)
        end
      elsif result.from_spring? && result.failure?
        handle_spring_error(result, &)
      else
        yield
      end
    end

    def handle_update_with_facade(facade, _context, &)
      result = facade.update(
        id: params[:id],
        attributes: params[:time_entry]&.to_unsafe_h || {},
        user: User.current
      )

      if result.delegate_to_controller?
        yield
      elsif result.from_spring? && result.success?
        respond_to do |format|
          format.api { render_api_ok }
          format.html(&)
        end
      elsif result.from_spring? && result.failure?
        handle_spring_error(result, &)
      else
        yield
      end
    end

    def handle_destroy_with_facade(facade, _context, &)
      result = facade.destroy(id: params[:id], user: User.current)

      if result.delegate_to_controller?
        yield
      elsif result.from_spring? && result.success?
        respond_to do |format|
          format.api { render_api_ok }
          format.html(&)
        end
      elsif result.from_spring? && result.failure?
        handle_spring_error(result, &)
      else
        yield
      end
    end

    def handle_spring_error(result, &)
      case result.status_code
      when 404
        render_404
      when 403
        render_403
      when 422
        respond_to do |format|
          format.api { render json: { errors: result.errors }, status: :unprocessable_entity }
          format.html(&)
        end
      else
        log_spring_failure(result)
        yield
      end
    end

    def log_spring_failure(result)
      Rails.logger.warn(
        JSON.generate(
          event: 'spring_boot_response_failure',
          status_code: result.status_code,
          errors: result.errors,
          correlation_id: Thread.current[:correlation_id],
          timestamp: Time.current.iso8601(3)
        )
      )
    end
  end
end
