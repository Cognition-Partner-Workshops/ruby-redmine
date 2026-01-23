# frozen_string_literal: true

module Integration
  class CircuitBreaker
    class CircuitOpenError < StandardError; end

    STATES = [:closed, :open, :half_open].freeze

    attr_reader :name, :state, :failure_count, :last_failure_time

    def initialize(failure_threshold: 5, recovery_timeout: 30, name: 'default')
      @failure_threshold = failure_threshold
      @recovery_timeout = recovery_timeout
      @name = name
      @state = :closed
      @failure_count = 0
      @last_failure_time = nil
      @mutex = Mutex.new
    end

    def call
      @mutex.synchronize do
        check_state_transition
        raise CircuitOpenError, "Circuit '#{@name}' is open" if @state == :open
      end

      begin
        result = yield
        record_success
        result
      rescue StandardError => e
        record_failure
        raise
      end
    end

    def open?
      @mutex.synchronize { @state == :open }
    end

    def closed?
      @mutex.synchronize { @state == :closed }
    end

    def half_open?
      @mutex.synchronize { @state == :half_open }
    end

    def reset!
      @mutex.synchronize do
        @state = :closed
        @failure_count = 0
        @last_failure_time = nil
        log_state_change(:closed, 'manual_reset')
      end
    end

    def stats
      @mutex.synchronize do
        {
          name: @name,
          state: @state,
          failure_count: @failure_count,
          failure_threshold: @failure_threshold,
          recovery_timeout: @recovery_timeout,
          last_failure_time: @last_failure_time&.iso8601,
          time_until_recovery: time_until_recovery
        }
      end
    end

    private

    def check_state_transition
      case @state
      when :open
        if recovery_timeout_elapsed?
          transition_to(:half_open, 'recovery_timeout_elapsed')
        end
      end
    end

    def record_success
      @mutex.synchronize do
        case @state
        when :half_open
          transition_to(:closed, 'successful_request_in_half_open')
          @failure_count = 0
        when :closed
          @failure_count = 0
        end
      end
    end

    def record_failure
      @mutex.synchronize do
        @failure_count += 1
        @last_failure_time = Time.current

        case @state
        when :half_open
          transition_to(:open, 'failure_in_half_open')
        when :closed
          if @failure_count >= @failure_threshold
            transition_to(:open, 'failure_threshold_reached')
          end
        end
      end
    end

    def transition_to(new_state, reason)
      old_state = @state
      @state = new_state
      log_state_change(new_state, reason, old_state)
    end

    def recovery_timeout_elapsed?
      return false unless @last_failure_time

      Time.current - @last_failure_time >= @recovery_timeout
    end

    def time_until_recovery
      return nil unless @state == :open && @last_failure_time

      remaining = @recovery_timeout - (Time.current - @last_failure_time)
      remaining.positive? ? remaining.round(2) : 0
    end

    def log_state_change(new_state, reason, old_state = nil)
      Rails.logger.info(
        JSON.generate(
          event: 'circuit_breaker_state_change',
          circuit_name: @name,
          old_state: old_state,
          new_state: new_state,
          reason: reason,
          failure_count: @failure_count,
          timestamp: Time.current.iso8601(3)
        )
      )
    end
  end
end
