# frozen_string_literal: true

# Integration Facade Initializer
# Add this to config/initializers/integration_facade.rb to enable the integration layer

module Integration
  class << self
    def setup!
      load_integration_modules
      configure_middleware
      configure_logging
    end

    private

    def load_integration_modules
      integration_path = Rails.root.join('3', 'INTEGRATION_FACADE')

      require integration_path.join('circuit_breaker')
      require integration_path.join('spring_boot_client')
      require integration_path.join('feature_flag_service')
      require integration_path.join('routing_decision_service')
      require integration_path.join('response_comparator')
      require integration_path.join('shadow_mode_metrics')
      require integration_path.join('time_entry_facade')
      require integration_path.join('correlation_id_middleware')
      require integration_path.join('integration_logger')
      require integration_path.join('admin_controller_concern')
    end

    def configure_middleware
      Rails.application.config.middleware.insert_before(
        Rails::Rack::Logger,
        Integration::CorrelationIdMiddleware
      )
    end

    def configure_logging
      if Rails.env.production?
        Rails.logger.formatter = proc do |severity, datetime, progname, msg|
          if msg.is_a?(String) && msg.start_with?('{')
            "#{msg}\n"
          else
            JSON.generate(
              level: severity,
              timestamp: datetime.iso8601(3),
              message: msg.to_s,
              correlation_id: Thread.current[:correlation_id],
              request_id: Thread.current[:request_id]
            ) + "\n"
          end
        end
      end
    end
  end
end

# Uncomment the following line in config/initializers/integration_facade.rb to enable:
# Integration.setup! if Rails.env.production? || ENV['ENABLE_SPRING_BOOT_INTEGRATION'] == 'true'
