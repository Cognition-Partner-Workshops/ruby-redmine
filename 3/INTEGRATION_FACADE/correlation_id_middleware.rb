# frozen_string_literal: true

module Integration
  class CorrelationIdMiddleware
    CORRELATION_ID_HEADER = 'X-Correlation-ID'
    REQUEST_ID_HEADER = 'X-Request-ID'

    def initialize(app)
      @app = app
    end

    def call(env)
      correlation_id = extract_or_generate_correlation_id(env)
      request_id = extract_or_generate_request_id(env)

      Thread.current[:correlation_id] = correlation_id
      Thread.current[:request_id] = request_id

      env['HTTP_X_CORRELATION_ID'] = correlation_id
      env['HTTP_X_REQUEST_ID'] = request_id

      log_request_start(env, correlation_id, request_id)

      start_time = Process.clock_gettime(Process::CLOCK_MONOTONIC)
      status, headers, response = @app.call(env)
      duration_ms = ((Process.clock_gettime(Process::CLOCK_MONOTONIC) - start_time) * 1000).round(2)

      headers[CORRELATION_ID_HEADER] = correlation_id
      headers[REQUEST_ID_HEADER] = request_id

      log_request_complete(env, correlation_id, request_id, status, duration_ms)

      [status, headers, response]
    ensure
      Thread.current[:correlation_id] = nil
      Thread.current[:request_id] = nil
    end

    private

    def extract_or_generate_correlation_id(env)
      env['HTTP_X_CORRELATION_ID'] || SecureRandom.uuid
    end

    def extract_or_generate_request_id(env)
      env['HTTP_X_REQUEST_ID'] || env['action_dispatch.request_id'] || SecureRandom.uuid
    end

    def log_request_start(env, correlation_id, request_id)
      return unless Rails.logger

      Rails.logger.info(
        JSON.generate(
          event: 'request_started',
          method: env['REQUEST_METHOD'],
          path: env['PATH_INFO'],
          query_string: env['QUERY_STRING'].presence,
          correlation_id: correlation_id,
          request_id: request_id,
          remote_ip: env['REMOTE_ADDR'],
          user_agent: env['HTTP_USER_AGENT'],
          timestamp: Time.current.iso8601(3)
        )
      )
    end

    def log_request_complete(env, correlation_id, request_id, status, duration_ms)
      return unless Rails.logger

      Rails.logger.info(
        JSON.generate(
          event: 'request_completed',
          method: env['REQUEST_METHOD'],
          path: env['PATH_INFO'],
          status: status,
          duration_ms: duration_ms,
          correlation_id: correlation_id,
          request_id: request_id,
          timestamp: Time.current.iso8601(3)
        )
      )
    end
  end
end
