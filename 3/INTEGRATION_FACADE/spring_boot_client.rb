# frozen_string_literal: true

module Integration
  class SpringBootClient
    include Singleton

    DEFAULT_TIMEOUT = 5
    DEFAULT_OPEN_TIMEOUT = 2

    class ServiceUnavailableError < StandardError; end
    class TimeoutError < StandardError; end
    class ResponseMismatchError < StandardError; end

    def initialize
      @base_url = ENV.fetch('SPRING_BOOT_URL', 'http://localhost:8080')
      @timeout = ENV.fetch('SPRING_BOOT_TIMEOUT', DEFAULT_TIMEOUT).to_i
      @open_timeout = ENV.fetch('SPRING_BOOT_OPEN_TIMEOUT', DEFAULT_OPEN_TIMEOUT).to_i
      @circuit_breaker = CircuitBreaker.new(
        failure_threshold: 5,
        recovery_timeout: 30,
        name: 'spring_boot'
      )
    end

    def get(path, params: {}, headers: {}, correlation_id: nil)
      execute_request(:get, path, params: params, headers: headers, correlation_id: correlation_id)
    end

    def post(path, body: {}, headers: {}, correlation_id: nil)
      execute_request(:post, path, body: body, headers: headers, correlation_id: correlation_id)
    end

    def put(path, body: {}, headers: {}, correlation_id: nil)
      execute_request(:put, path, body: body, headers: headers, correlation_id: correlation_id)
    end

    def delete(path, headers: {}, correlation_id: nil)
      execute_request(:delete, path, headers: headers, correlation_id: correlation_id)
    end

    def healthy?
      response = get('/actuator/health', correlation_id: SecureRandom.uuid)
      response[:status] == 'UP'
    rescue StandardError
      false
    end

    def circuit_open?
      @circuit_breaker.open?
    end

    private

    def execute_request(method, path, params: {}, body: {}, headers: {}, correlation_id: nil)
      correlation_id ||= SecureRandom.uuid
      start_time = Process.clock_gettime(Process::CLOCK_MONOTONIC)

      @circuit_breaker.call do
        response = perform_http_request(method, path, params, body, headers, correlation_id)
        duration_ms = ((Process.clock_gettime(Process::CLOCK_MONOTONIC) - start_time) * 1000).round(2)

        log_request_completion(method, path, response.code, duration_ms, correlation_id)

        parse_response(response)
      end
    rescue Net::OpenTimeout, Net::ReadTimeout => e
      duration_ms = ((Process.clock_gettime(Process::CLOCK_MONOTONIC) - start_time) * 1000).round(2)
      log_request_failure(method, path, 'timeout', duration_ms, correlation_id, e)
      raise TimeoutError, "Request to Spring Boot timed out: #{e.message}"
    rescue Errno::ECONNREFUSED, Errno::EHOSTUNREACH, SocketError => e
      duration_ms = ((Process.clock_gettime(Process::CLOCK_MONOTONIC) - start_time) * 1000).round(2)
      log_request_failure(method, path, 'connection_failed', duration_ms, correlation_id, e)
      raise ServiceUnavailableError, "Spring Boot service unavailable: #{e.message}"
    rescue CircuitBreaker::CircuitOpenError => e
      log_circuit_open(method, path, correlation_id)
      raise ServiceUnavailableError, "Circuit breaker open: #{e.message}"
    end

    def perform_http_request(method, path, params, body, headers, correlation_id)
      uri = build_uri(path, params)
      http = build_http_client(uri)
      request = build_request(method, uri, body, headers, correlation_id)

      http.request(request)
    end

    def build_uri(path, params)
      uri = URI.join(@base_url, path)
      uri.query = URI.encode_www_form(params) if params.any?
      uri
    end

    def build_http_client(uri)
      http = Net::HTTP.new(uri.host, uri.port)
      http.use_ssl = uri.scheme == 'https'
      http.open_timeout = @open_timeout
      http.read_timeout = @timeout
      http
    end

    def build_request(method, uri, body, headers, correlation_id)
      request_class = {
        get: Net::HTTP::Get,
        post: Net::HTTP::Post,
        put: Net::HTTP::Put,
        delete: Net::HTTP::Delete
      }[method]

      request = request_class.new(uri)
      request['Content-Type'] = 'application/json'
      request['Accept'] = 'application/json'
      request['X-Correlation-ID'] = correlation_id
      request['X-Source'] = 'rails-facade'

      headers.each { |key, value| request[key] = value }

      if [:post, :put].include?(method) && body.any?
        request.body = body.to_json
      end

      request
    end

    def parse_response(response)
      {
        status_code: response.code.to_i,
        body: response.body.present? ? JSON.parse(response.body, symbolize_names: true) : nil,
        headers: response.to_hash
      }
    rescue JSON::ParserError => e
      {
        status_code: response.code.to_i,
        body: response.body,
        headers: response.to_hash,
        parse_error: e.message
      }
    end

    def log_request_completion(method, path, status_code, duration_ms, correlation_id)
      Rails.logger.info(
        JSON.generate(
          event: 'spring_boot_request_completed',
          method: method.to_s.upcase,
          path: path,
          status_code: status_code,
          duration_ms: duration_ms,
          correlation_id: correlation_id,
          timestamp: Time.current.iso8601(3)
        )
      )
    end

    def log_request_failure(method, path, failure_type, duration_ms, correlation_id, error)
      Rails.logger.error(
        JSON.generate(
          event: 'spring_boot_request_failed',
          method: method.to_s.upcase,
          path: path,
          failure_type: failure_type,
          duration_ms: duration_ms,
          correlation_id: correlation_id,
          error_class: error.class.name,
          error_message: error.message,
          timestamp: Time.current.iso8601(3)
        )
      )
    end

    def log_circuit_open(method, path, correlation_id)
      Rails.logger.warn(
        JSON.generate(
          event: 'spring_boot_circuit_open',
          method: method.to_s.upcase,
          path: path,
          correlation_id: correlation_id,
          timestamp: Time.current.iso8601(3)
        )
      )
    end
  end
end
