# frozen_string_literal: true

module Integration
  class RoutingDecisionService
    include Singleton

    DECISION_OUTCOMES = [:route_to_rails, :route_to_spring, :route_to_spring_with_fallback, :shadow_mode].freeze

    def initialize
      @feature_flags = FeatureFlagService.instance
      @spring_client = SpringBootClient.instance
    end

    def decide(feature_name, context: {})
      correlation_id = context[:correlation_id] || SecureRandom.uuid
      start_time = Process.clock_gettime(Process::CLOCK_MONOTONIC)

      decision = make_decision(feature_name, context)
      duration_ms = ((Process.clock_gettime(Process::CLOCK_MONOTONIC) - start_time) * 1000).round(2)

      log_routing_decision(feature_name, decision, context, correlation_id, duration_ms)

      RoutingDecision.new(
        outcome: decision[:outcome],
        reason: decision[:reason],
        correlation_id: correlation_id,
        feature_name: feature_name,
        context: context
      )
    end

    private

    def make_decision(feature_name, context)
      if @spring_client.circuit_open?
        return { outcome: :route_to_rails, reason: 'circuit_breaker_open' }
      end

      strategy = @feature_flags.routing_strategy(feature_name, context: context)

      case strategy
      when :rails_only
        { outcome: :route_to_rails, reason: 'strategy_rails_only' }
      when :spring_only
        { outcome: :route_to_spring, reason: 'strategy_spring_only' }
      when :spring_with_fallback
        { outcome: :route_to_spring_with_fallback, reason: 'strategy_spring_with_fallback' }
      when :shadow_mode
        { outcome: :shadow_mode, reason: 'strategy_shadow_mode' }
      when :percentage_rollout
        determine_percentage_decision(feature_name, context)
      else
        { outcome: :route_to_rails, reason: 'unknown_strategy_fallback' }
      end
    end

    def determine_percentage_decision(feature_name, context)
      flag = @feature_flags.get_flag("routing_#{feature_name}")
      percentage = flag&.dig(:rollout_percentage) || 0

      if percentage <= 0
        { outcome: :route_to_rails, reason: 'percentage_zero' }
      elsif percentage >= 100
        { outcome: :route_to_spring_with_fallback, reason: 'percentage_full' }
      else
        identifier = context[:user_id] || context[:request_id] || SecureRandom.uuid
        bucket = Digest::MD5.hexdigest(identifier.to_s).hex % 100

        if bucket < percentage
          { outcome: :route_to_spring_with_fallback, reason: "percentage_rollout_#{percentage}_in_bucket" }
        else
          { outcome: :route_to_rails, reason: "percentage_rollout_#{percentage}_out_of_bucket" }
        end
      end
    end

    def log_routing_decision(feature_name, decision, context, correlation_id, duration_ms)
      Rails.logger.info(
        JSON.generate(
          event: 'routing_decision',
          feature_name: feature_name,
          outcome: decision[:outcome],
          reason: decision[:reason],
          user_id: context[:user_id],
          tenant_id: context[:tenant_id],
          project_id: context[:project_id],
          correlation_id: correlation_id,
          duration_ms: duration_ms,
          timestamp: Time.current.iso8601(3)
        )
      )
    end
  end

  class RoutingDecision
    attr_reader :outcome, :reason, :correlation_id, :feature_name, :context

    def initialize(outcome:, reason:, correlation_id:, feature_name:, context:)
      @outcome = outcome
      @reason = reason
      @correlation_id = correlation_id
      @feature_name = feature_name
      @context = context
    end

    def route_to_rails?
      @outcome == :route_to_rails
    end

    def route_to_spring?
      @outcome == :route_to_spring || @outcome == :route_to_spring_with_fallback
    end

    def fallback_enabled?
      @outcome == :route_to_spring_with_fallback
    end

    def shadow_mode?
      @outcome == :shadow_mode
    end

    def to_h
      {
        outcome: @outcome,
        reason: @reason,
        correlation_id: @correlation_id,
        feature_name: @feature_name,
        context: @context
      }
    end
  end
end
