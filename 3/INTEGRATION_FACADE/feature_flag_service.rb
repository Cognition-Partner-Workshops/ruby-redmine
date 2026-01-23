# frozen_string_literal: true

module Integration
  class FeatureFlagService
    include Singleton

    ROUTING_STRATEGIES = [:rails_only, :spring_only, :spring_with_fallback, :shadow_mode, :percentage_rollout].freeze

    def initialize
      @flags = {}
      @mutex = Mutex.new
      load_default_flags
    end

    def enabled?(flag_name, context: {})
      flag = get_flag(flag_name)
      return false unless flag

      evaluate_flag(flag, context)
    end

    def routing_strategy(feature_name, context: {})
      flag = get_flag("routing_#{feature_name}")
      return :rails_only unless flag && flag[:enabled]

      strategy = flag[:strategy] || :rails_only

      if strategy == :percentage_rollout
        determine_percentage_routing(flag, context)
      else
        strategy
      end
    end

    def get_flag(flag_name)
      @mutex.synchronize { @flags[flag_name.to_sym] }
    end

    def set_flag(flag_name, config)
      @mutex.synchronize do
        old_value = @flags[flag_name.to_sym]
        @flags[flag_name.to_sym] = config.merge(updated_at: Time.current)
        log_flag_change(flag_name, old_value, config)
      end
    end

    def all_flags
      @mutex.synchronize { @flags.dup }
    end

    def reset_to_defaults!
      @mutex.synchronize do
        @flags = {}
        load_default_flags
        log_flags_reset
      end
    end

    def tenant_enabled_for_flag?(flag_name, tenant_id)
      flag = get_flag(flag_name)
      return false unless flag && flag[:enabled]

      tenant_list = flag[:enabled_tenants] || []
      tenant_list.include?(tenant_id.to_s) || tenant_list.include?('*')
    end

    def user_in_rollout?(flag_name, user_id)
      flag = get_flag(flag_name)
      return false unless flag && flag[:enabled]

      percentage = flag[:rollout_percentage] || 0
      return false if percentage <= 0
      return true if percentage >= 100

      bucket = user_id.to_i % 100
      bucket < percentage
    end

    private

    def load_default_flags
      @flags = {
        routing_time_entries: {
          enabled: false,
          strategy: :rails_only,
          rollout_percentage: 0,
          enabled_tenants: [],
          enabled_users: [],
          description: 'Route time entry requests to Spring Boot',
          created_at: Time.current,
          updated_at: Time.current
        },
        spring_boot_shadow_mode: {
          enabled: false,
          strategy: :shadow_mode,
          description: 'Mirror requests to Spring Boot without affecting responses',
          created_at: Time.current,
          updated_at: Time.current
        },
        spring_boot_fallback_enabled: {
          enabled: true,
          description: 'Enable fallback to Rails when Spring Boot fails',
          created_at: Time.current,
          updated_at: Time.current
        },
        spring_boot_response_comparison: {
          enabled: false,
          description: 'Compare Spring Boot responses with Rails responses in shadow mode',
          created_at: Time.current,
          updated_at: Time.current
        },
        correlation_id_propagation: {
          enabled: true,
          description: 'Propagate correlation IDs to Spring Boot',
          created_at: Time.current,
          updated_at: Time.current
        }
      }
    end

    def evaluate_flag(flag, context)
      return false unless flag[:enabled]

      if flag[:enabled_tenants]&.any?
        tenant_id = context[:tenant_id]
        return false unless tenant_id && check_tenant_enabled(flag, tenant_id)
      end

      if flag[:enabled_users]&.any?
        user_id = context[:user_id]
        return false unless user_id && flag[:enabled_users].include?(user_id.to_s)
      end

      if flag[:rollout_percentage] && flag[:rollout_percentage] < 100
        user_id = context[:user_id] || context[:request_id]
        return false unless user_id && user_in_rollout_bucket?(flag[:rollout_percentage], user_id)
      end

      true
    end

    def check_tenant_enabled(flag, tenant_id)
      tenant_list = flag[:enabled_tenants] || []
      tenant_list.include?(tenant_id.to_s) || tenant_list.include?('*')
    end

    def user_in_rollout_bucket?(percentage, identifier)
      bucket = Digest::MD5.hexdigest(identifier.to_s).hex % 100
      bucket < percentage
    end

    def determine_percentage_routing(flag, context)
      percentage = flag[:rollout_percentage] || 0
      return :rails_only if percentage <= 0
      return :spring_with_fallback if percentage >= 100

      identifier = context[:user_id] || context[:request_id] || SecureRandom.uuid
      bucket = Digest::MD5.hexdigest(identifier.to_s).hex % 100

      if bucket < percentage
        :spring_with_fallback
      else
        :rails_only
      end
    end

    def log_flag_change(flag_name, old_value, new_value)
      Rails.logger.info(
        JSON.generate(
          event: 'feature_flag_changed',
          flag_name: flag_name,
          old_enabled: old_value&.dig(:enabled),
          new_enabled: new_value[:enabled],
          old_strategy: old_value&.dig(:strategy),
          new_strategy: new_value[:strategy],
          old_percentage: old_value&.dig(:rollout_percentage),
          new_percentage: new_value[:rollout_percentage],
          timestamp: Time.current.iso8601(3)
        )
      )
    end

    def log_flags_reset
      Rails.logger.info(
        JSON.generate(
          event: 'feature_flags_reset',
          timestamp: Time.current.iso8601(3)
        )
      )
    end
  end
end
