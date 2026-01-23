# frozen_string_literal: true

module Integration
  class IntegrationLogger
    include Singleton

    EVENTS = {
      routing_decision: 'routing_decision',
      spring_request: 'spring_boot_request',
      spring_response: 'spring_boot_response',
      fallback_triggered: 'fallback_triggered',
      circuit_breaker_state: 'circuit_breaker_state',
      response_comparison: 'response_comparison',
      feature_flag_evaluation: 'feature_flag_evaluation'
    }.freeze

    def log_routing_decision(decision:, context:)
      log_event(
        EVENTS[:routing_decision],
        outcome: decision.outcome,
        reason: decision.reason,
        feature_name: decision.feature_name,
        correlation_id: decision.correlation_id,
        user_id: context[:user_id],
        tenant_id: context[:tenant_id],
        project_id: context[:project_id]
      )
    end

    def log_spring_request(method:, path:, correlation_id:, headers: {})
      log_event(
        EVENTS[:spring_request],
        method: method.to_s.upcase,
        path: path,
        correlation_id: correlation_id,
        has_auth_header: headers.key?('X-Redmine-API-Key') || headers.key?('Authorization')
      )
    end

    def log_spring_response(method:, path:, status_code:, duration_ms:, correlation_id:, success:)
      log_event(
        EVENTS[:spring_response],
        method: method.to_s.upcase,
        path: path,
        status_code: status_code,
        duration_ms: duration_ms,
        correlation_id: correlation_id,
        success: success
      )
    end

    def log_fallback(reason:, error_class:, error_message:, correlation_id:, feature_name:)
      log_event(
        EVENTS[:fallback_triggered],
        reason: reason,
        error_class: error_class,
        error_message: error_message,
        correlation_id: correlation_id,
        feature_name: feature_name,
        severity: 'warn'
      )
    end

    def log_circuit_breaker_state(circuit_name:, state:, failure_count:, reason:)
      log_event(
        EVENTS[:circuit_breaker_state],
        circuit_name: circuit_name,
        state: state,
        failure_count: failure_count,
        reason: reason
      )
    end

    def log_response_comparison(correlation_id:, match:, differences: [])
      log_event(
        EVENTS[:response_comparison],
        correlation_id: correlation_id,
        match: match,
        difference_count: differences.length,
        differences: differences.first(10),
        severity: match ? 'info' : 'warn'
      )
    end

    def log_feature_flag_evaluation(flag_name:, enabled:, context:, reason:)
      log_event(
        EVENTS[:feature_flag_evaluation],
        flag_name: flag_name,
        enabled: enabled,
        user_id: context[:user_id],
        tenant_id: context[:tenant_id],
        reason: reason
      )
    end

    private

    def log_event(event_type, **attributes)
      severity = attributes.delete(:severity) || 'info'
      correlation_id = attributes[:correlation_id] || Thread.current[:correlation_id]

      payload = {
        event: event_type,
        correlation_id: correlation_id,
        request_id: Thread.current[:request_id],
        timestamp: Time.current.iso8601(3)
      }.merge(attributes)

      message = JSON.generate(payload)

      case severity
      when 'debug'
        Rails.logger.debug(message)
      when 'warn'
        Rails.logger.warn(message)
      when 'error'
        Rails.logger.error(message)
      else
        Rails.logger.info(message)
      end
    end
  end
end
