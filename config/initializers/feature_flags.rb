# frozen_string_literal: true

# Feature Flags Configuration for Spring Boot Integration
# This initializer configures the routing flags for the strangler fig migration.
#
# Environment Variables:
#   ENABLE_SPRING_BOOT_INTEGRATION - Master switch (default: false)
#   SPRING_BOOT_URL - Spring Boot service URL (default: http://localhost:8080)
#   SPRING_BOOT_TIMEOUT - Request timeout in seconds (default: 5)
#   SPRING_BOOT_OPEN_TIMEOUT - Connection timeout in seconds (default: 2)
#   SHADOW_MODE_ENABLED - Enable shadow mode for validation (default: false)
#   CANARY_ROLLOUT_PERCENTAGE - Percentage of traffic to route to Spring Boot (default: 0)

if defined?(Integration) && (Rails.env.production? || ENV['ENABLE_SPRING_BOOT_INTEGRATION'] == 'true')
  Rails.application.config.after_initialize do
    feature_flags = Integration::FeatureFlagService.instance

    shadow_mode_enabled = ENV['SHADOW_MODE_ENABLED'] == 'true'
    canary_percentage = ENV.fetch('CANARY_ROLLOUT_PERCENTAGE', '0').to_i
    response_comparison_enabled = ENV['RESPONSE_COMPARISON_ENABLED'] == 'true'

    if shadow_mode_enabled
      feature_flags.set_flag(:routing_time_entries, {
                               enabled: true,
        strategy: :shadow_mode,
        description: 'Route time entry requests with shadow mode mirroring'
                             })

      feature_flags.set_flag(:spring_boot_shadow_mode, {
                               enabled: true,
        description: 'Mirror requests to Spring Boot without affecting responses'
                             })

      feature_flags.set_flag(:spring_boot_response_comparison, {
                               enabled: response_comparison_enabled,
        description: 'Compare Spring Boot responses with Rails responses in shadow mode'
                             })

      Rails.logger.info(
        JSON.generate(
          event: 'feature_flags_configured',
          mode: 'shadow_mode',
          response_comparison: response_comparison_enabled,
          timestamp: Time.current.iso8601(3)
        )
      )
    elsif canary_percentage.positive?
      feature_flags.set_flag(:routing_time_entries, {
                               enabled: true,
        strategy: :percentage_rollout,
        rollout_percentage: canary_percentage,
        description: "Route #{canary_percentage}% of time entry requests to Spring Boot"
                             })

      Rails.logger.info(
        JSON.generate(
          event: 'feature_flags_configured',
          mode: 'canary_rollout',
          percentage: canary_percentage,
          timestamp: Time.current.iso8601(3)
        )
      )
    end

    feature_flags.set_flag(:spring_boot_fallback_enabled, {
                             enabled: true,
      description: 'Enable fallback to Rails when Spring Boot fails'
                           })

    feature_flags.set_flag(:correlation_id_propagation, {
                             enabled: true,
      description: 'Propagate correlation IDs to Spring Boot'
                           })
  end
end
