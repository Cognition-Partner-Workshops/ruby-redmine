# frozen_string_literal: true

module Integration
  class TimeEntryFacade
    include Singleton

    def initialize
      @routing_service = RoutingDecisionService.instance
      @spring_client = SpringBootClient.instance
      @feature_flags = FeatureFlagService.instance
      @shadow_metrics = ShadowModeMetrics.instance
    end

    def list(user:, project: nil, params: {})
      context = build_context(user: user, project: project)
      decision = @routing_service.decide('time_entries', context: context)

      execute_with_routing(decision) do |target|
        case target
        when :spring
          spring_list_time_entries(params, user, decision.correlation_id)
        when :rails
          rails_list_time_entries(params, user, project)
        end
      end
    end

    def show(id:, user:)
      context = build_context(user: user)
      decision = @routing_service.decide('time_entries', context: context)

      execute_with_routing(decision) do |target|
        case target
        when :spring
          spring_show_time_entry(id, user, decision.correlation_id)
        when :rails
          rails_show_time_entry(id, user)
        end
      end
    end

    def create(attributes:, user:, project: nil, issue: nil)
      context = build_context(user: user, project: project)
      decision = @routing_service.decide('time_entries', context: context)

      execute_with_routing(decision) do |target|
        case target
        when :spring
          spring_create_time_entry(attributes, user, decision.correlation_id)
        when :rails
          rails_create_time_entry(attributes, user, project, issue)
        end
      end
    end

    def update(id:, attributes:, user:)
      context = build_context(user: user)
      decision = @routing_service.decide('time_entries', context: context)

      execute_with_routing(decision) do |target|
        case target
        when :spring
          spring_update_time_entry(id, attributes, user, decision.correlation_id)
        when :rails
          rails_update_time_entry(id, attributes, user)
        end
      end
    end

    def destroy(id:, user:)
      context = build_context(user: user)
      decision = @routing_service.decide('time_entries', context: context)

      execute_with_routing(decision) do |target|
        case target
        when :spring
          spring_destroy_time_entry(id, user, decision.correlation_id)
        when :rails
          rails_destroy_time_entry(id, user)
        end
      end
    end

    def bulk_update(ids:, attributes:, user:)
      context = build_context(user: user)
      decision = @routing_service.decide('time_entries', context: context)

      execute_with_routing(decision) do |target|
        case target
        when :spring
          spring_bulk_update_time_entries(ids, attributes, user, decision.correlation_id)
        when :rails
          rails_bulk_update_time_entries(ids, attributes, user)
        end
      end
    end

    def bulk_destroy(ids:, user:)
      context = build_context(user: user)
      decision = @routing_service.decide('time_entries', context: context)

      execute_with_routing(decision) do |target|
        case target
        when :spring
          spring_bulk_destroy_time_entries(ids, user, decision.correlation_id)
        when :rails
          rails_bulk_destroy_time_entries(ids, user)
        end
      end
    end

    private

    def build_context(user:, project: nil)
      {
        user_id: user&.id,
        tenant_id: extract_tenant_id(user),
        project_id: project&.id,
        request_id: Thread.current[:request_id],
        correlation_id: Thread.current[:correlation_id]
      }
    end

    def extract_tenant_id(user)
      return nil unless user

      if user.respond_to?(:tenant_id)
        user.tenant_id
      elsif user.respond_to?(:custom_field_value)
        user.custom_field_value('tenant_id')
      end
    end

    def execute_with_routing(decision, &)
      if decision.shadow_mode?
        execute_shadow_mode(decision, &)
      elsif decision.route_to_spring?
        execute_spring_with_fallback(decision, &)
      else
        yield(:rails)
      end
    end

    def execute_spring_with_fallback(decision, &)
      start_time = Process.clock_gettime(Process::CLOCK_MONOTONIC)

      begin
        result = yield(:spring)
        log_execution_success(:spring, decision, start_time)
        result
      rescue SpringBootClient::ServiceUnavailableError, SpringBootClient::TimeoutError => e
        if decision.fallback_enabled?
          log_fallback_triggered(decision, e, start_time)
          yield(:rails)
        else
          raise
        end
      end
    end

    def execute_shadow_mode(decision, &)
      rails_start_time = Process.clock_gettime(Process::CLOCK_MONOTONIC)
      rails_result = yield(:rails)
      rails_duration_ms = ((Process.clock_gettime(Process::CLOCK_MONOTONIC) - rails_start_time) * 1000).round(2)

      if @feature_flags.enabled?(:spring_boot_shadow_mode)
        execute_shadow_comparison(decision, rails_result, rails_duration_ms, &)
      end

      rails_result
    end

    def execute_shadow_comparison(decision, rails_result, rails_duration_ms, &)
      Thread.new do
        spring_start_time = Process.clock_gettime(Process::CLOCK_MONOTONIC)
        spring_result = yield(:spring)
        spring_duration_ms = ((Process.clock_gettime(Process::CLOCK_MONOTONIC) - spring_start_time) * 1000).round(2)

        if @feature_flags.enabled?(:spring_boot_response_comparison)
          compare_and_record_responses(
            rails_result: rails_result,
            spring_result: spring_result,
            rails_duration_ms: rails_duration_ms,
            spring_duration_ms: spring_duration_ms,
            decision: decision
          )
        end
      rescue StandardError => e
        handle_shadow_mode_error(decision, e)
      end
    end

    def compare_and_record_responses(rails_result:, spring_result:, rails_duration_ms:, spring_duration_ms:, decision:)
      differences = ResponseComparator.compare(rails_result, spring_result)
      match = differences.empty?

      @shadow_metrics.record_comparison(
        match: match,
        rails_duration_ms: rails_duration_ms,
        spring_duration_ms: spring_duration_ms,
        differences: differences,
        correlation_id: decision.correlation_id
      )

      if match
        log_response_match(decision)
      else
        log_response_mismatch(decision, differences)
        check_mismatch_threshold_alert(decision)
      end
    end

    def handle_shadow_mode_error(decision, error)
      @shadow_metrics.record_shadow_error(
        error_class: error.class.name,
        error_message: error.message,
        correlation_id: decision.correlation_id
      )
      log_shadow_mode_error(decision, error)
    end

    def check_mismatch_threshold_alert(decision)
      return unless @shadow_metrics.mismatch_rate_exceeds_threshold?

      Rails.logger.warn(
        JSON.generate(
          event: 'mismatch_rate_threshold_exceeded',
          feature_name: decision.feature_name,
          correlation_id: decision.correlation_id,
          current_rate: @shadow_metrics.current_hour_mismatch_rate.round(4),
          threshold: ShadowModeMetrics::MISMATCH_RATE_THRESHOLD,
          timestamp: Time.current.iso8601(3)
        )
      )
    end

    def spring_list_time_entries(params, user, correlation_id)
      headers = build_auth_headers(user)
      response = @spring_client.get('/time_entries.json', params: params, headers: headers, correlation_id: correlation_id)

      transform_spring_list_response(response)
    end

    def spring_show_time_entry(id, user, correlation_id)
      headers = build_auth_headers(user)
      response = @spring_client.get("/time_entries/#{id}.json", headers: headers, correlation_id: correlation_id)

      transform_spring_show_response(response)
    end

    def spring_create_time_entry(attributes, user, correlation_id)
      headers = build_auth_headers(user)
      body = { time_entry: attributes }
      response = @spring_client.post('/time_entries.json', body: body, headers: headers, correlation_id: correlation_id)

      transform_spring_create_response(response)
    end

    def spring_update_time_entry(id, attributes, user, correlation_id)
      headers = build_auth_headers(user)
      body = { time_entry: attributes }
      response = @spring_client.put("/time_entries/#{id}.json", body: body, headers: headers, correlation_id: correlation_id)

      transform_spring_update_response(response)
    end

    def spring_destroy_time_entry(id, user, correlation_id)
      headers = build_auth_headers(user)
      response = @spring_client.delete("/time_entries/#{id}.json", headers: headers, correlation_id: correlation_id)

      transform_spring_destroy_response(response)
    end

    def spring_bulk_update_time_entries(ids, attributes, user, correlation_id)
      headers = build_auth_headers(user)
      body = { ids: ids, time_entry: attributes }
      response = @spring_client.put('/time_entries/bulk_update.json', body: body, headers: headers, correlation_id: correlation_id)

      transform_spring_bulk_response(response)
    end

    def spring_bulk_destroy_time_entries(ids, user, correlation_id)
      headers = build_auth_headers(user)
      body = { ids: ids }
      response = @spring_client.delete('/time_entries/bulk_destroy.json', body: body, headers: headers, correlation_id: correlation_id)

      transform_spring_bulk_response(response)
    end

    def rails_list_time_entries(params, user, project)
      FacadeResult.new(
        success: true,
        data: { source: :rails, delegate_to_controller: true },
        source: :rails
      )
    end

    def rails_show_time_entry(id, user)
      FacadeResult.new(
        success: true,
        data: { source: :rails, delegate_to_controller: true },
        source: :rails
      )
    end

    def rails_create_time_entry(attributes, user, project, issue)
      FacadeResult.new(
        success: true,
        data: { source: :rails, delegate_to_controller: true },
        source: :rails
      )
    end

    def rails_update_time_entry(id, attributes, user)
      FacadeResult.new(
        success: true,
        data: { source: :rails, delegate_to_controller: true },
        source: :rails
      )
    end

    def rails_destroy_time_entry(id, user)
      FacadeResult.new(
        success: true,
        data: { source: :rails, delegate_to_controller: true },
        source: :rails
      )
    end

    def rails_bulk_update_time_entries(ids, attributes, user)
      FacadeResult.new(
        success: true,
        data: { source: :rails, delegate_to_controller: true },
        source: :rails
      )
    end

    def rails_bulk_destroy_time_entries(ids, user)
      FacadeResult.new(
        success: true,
        data: { source: :rails, delegate_to_controller: true },
        source: :rails
      )
    end

    def build_auth_headers(user)
      return {} unless user

      if user.api_key.present?
        { 'X-Redmine-API-Key' => user.api_key }
      else
        {}
      end
    end

    def transform_spring_list_response(response)
      if response[:status_code] == 200
        FacadeResult.new(
          success: true,
          data: response[:body],
          source: :spring,
          status_code: response[:status_code]
        )
      else
        FacadeResult.new(
          success: false,
          errors: extract_errors(response),
          source: :spring,
          status_code: response[:status_code]
        )
      end
    end

    def transform_spring_show_response(response)
      case response[:status_code]
      when 200
        FacadeResult.new(
          success: true,
          data: response[:body],
          source: :spring,
          status_code: response[:status_code]
        )
      when 404
        FacadeResult.new(
          success: false,
          errors: ['Time entry not found'],
          source: :spring,
          status_code: 404
        )
      when 403
        FacadeResult.new(
          success: false,
          errors: ['Access denied'],
          source: :spring,
          status_code: 403
        )
      else
        FacadeResult.new(
          success: false,
          errors: extract_errors(response),
          source: :spring,
          status_code: response[:status_code]
        )
      end
    end

    def transform_spring_create_response(response)
      case response[:status_code]
      when 201
        FacadeResult.new(
          success: true,
          data: response[:body],
          source: :spring,
          status_code: 201
        )
      when 422
        FacadeResult.new(
          success: false,
          errors: extract_errors(response),
          source: :spring,
          status_code: 422
        )
      else
        FacadeResult.new(
          success: false,
          errors: extract_errors(response),
          source: :spring,
          status_code: response[:status_code]
        )
      end
    end

    def transform_spring_update_response(response)
      case response[:status_code]
      when 200, 204
        FacadeResult.new(
          success: true,
          data: response[:body],
          source: :spring,
          status_code: response[:status_code]
        )
      when 404
        FacadeResult.new(
          success: false,
          errors: ['Time entry not found'],
          source: :spring,
          status_code: 404
        )
      when 422
        FacadeResult.new(
          success: false,
          errors: extract_errors(response),
          source: :spring,
          status_code: 422
        )
      else
        FacadeResult.new(
          success: false,
          errors: extract_errors(response),
          source: :spring,
          status_code: response[:status_code]
        )
      end
    end

    def transform_spring_destroy_response(response)
      case response[:status_code]
      when 200, 204
        FacadeResult.new(
          success: true,
          data: nil,
          source: :spring,
          status_code: response[:status_code]
        )
      when 404
        FacadeResult.new(
          success: false,
          errors: ['Time entry not found'],
          source: :spring,
          status_code: 404
        )
      else
        FacadeResult.new(
          success: false,
          errors: extract_errors(response),
          source: :spring,
          status_code: response[:status_code]
        )
      end
    end

    def transform_spring_bulk_response(response)
      case response[:status_code]
      when 200, 204
        FacadeResult.new(
          success: true,
          data: response[:body],
          source: :spring,
          status_code: response[:status_code]
        )
      else
        FacadeResult.new(
          success: false,
          errors: extract_errors(response),
          source: :spring,
          status_code: response[:status_code]
        )
      end
    end

    def extract_errors(response)
      body = response[:body]
      return ['Unknown error'] unless body

      if body.is_a?(Hash) && body[:errors]
        Array(body[:errors])
      elsif body.is_a?(String)
        [body]
      else
        ['Unknown error']
      end
    end

    def log_execution_success(target, decision, start_time)
      duration_ms = ((Process.clock_gettime(Process::CLOCK_MONOTONIC) - start_time) * 1000).round(2)

      Rails.logger.info(
        JSON.generate(
          event: 'facade_execution_success',
          target: target,
          feature_name: decision.feature_name,
          correlation_id: decision.correlation_id,
          duration_ms: duration_ms,
          timestamp: Time.current.iso8601(3)
        )
      )
    end

    def log_fallback_triggered(decision, error, start_time)
      duration_ms = ((Process.clock_gettime(Process::CLOCK_MONOTONIC) - start_time) * 1000).round(2)

      Rails.logger.warn(
        JSON.generate(
          event: 'facade_fallback_triggered',
          feature_name: decision.feature_name,
          correlation_id: decision.correlation_id,
          error_class: error.class.name,
          error_message: error.message,
          duration_ms: duration_ms,
          timestamp: Time.current.iso8601(3)
        )
      )
    end

    def log_shadow_mode_error(decision, error)
      Rails.logger.error(
        JSON.generate(
          event: 'shadow_mode_error',
          feature_name: decision.feature_name,
          correlation_id: decision.correlation_id,
          error_class: error.class.name,
          error_message: error.message,
          timestamp: Time.current.iso8601(3)
        )
      )
    end

    def log_response_mismatch(decision, differences)
      Rails.logger.warn(
        JSON.generate(
          event: 'response_mismatch',
          feature_name: decision.feature_name,
          correlation_id: decision.correlation_id,
          differences: differences,
          timestamp: Time.current.iso8601(3)
        )
      )
    end

    def log_response_match(decision)
      Rails.logger.info(
        JSON.generate(
          event: 'response_match',
          feature_name: decision.feature_name,
          correlation_id: decision.correlation_id,
          timestamp: Time.current.iso8601(3)
        )
      )
    end
  end

  class FacadeResult
    attr_reader :data, :errors, :source, :status_code

    def initialize(success:, source:, data: nil, errors: nil, status_code: nil)
      @success = success
      @data = data
      @errors = errors || []
      @source = source
      @status_code = status_code
    end

    def success?
      @success
    end

    def failure?
      !@success
    end

    def delegate_to_controller?
      @data.is_a?(Hash) && @data[:delegate_to_controller]
    end

    def from_spring?
      @source == :spring
    end

    def from_rails?
      @source == :rails
    end

    def to_h
      {
        success: @success,
        data: @data,
        errors: @errors,
        source: @source,
        status_code: @status_code
      }
    end
  end
end
