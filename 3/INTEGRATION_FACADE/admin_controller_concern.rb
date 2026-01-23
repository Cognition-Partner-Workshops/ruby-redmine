# frozen_string_literal: true

module Integration
  module AdminControllerConcern
    extend ActiveSupport::Concern

    ADMIN_ACTIONS = [
      :integration_status, :feature_flags, :update_feature_flag,
      :circuit_breaker_status, :reset_circuit_breaker,
      :shadow_mode_metrics, :reset_shadow_mode_metrics
    ].freeze

    included do
      before_action :require_admin, only: ADMIN_ACTIONS
    end

    def integration_status
      @spring_boot_healthy = SpringBootClient.instance.healthy?
      @circuit_breaker_stats = SpringBootClient.instance.circuit_open? ? 'open' : 'closed'
      @feature_flags = FeatureFlagService.instance.all_flags

      respond_to do |format|
        format.html
        format.json do
          render json: {
            spring_boot: {
              healthy: @spring_boot_healthy,
              circuit_breaker: @circuit_breaker_stats
            },
            feature_flags: @feature_flags
          }
        end
      end
    end

    def feature_flags
      @flags = FeatureFlagService.instance.all_flags

      respond_to do |format|
        format.html
        format.json { render json: { feature_flags: @flags } }
      end
    end

    def update_feature_flag
      flag_name = params[:flag_name]
      config = {
        enabled: params[:enabled] == 'true' || params[:enabled] == true,
        strategy: params[:strategy]&.to_sym,
        rollout_percentage: params[:rollout_percentage]&.to_i,
        enabled_tenants: params[:enabled_tenants] || [],
        enabled_users: params[:enabled_users] || []
      }.compact

      FeatureFlagService.instance.set_flag(flag_name, config)

      respond_to do |format|
        format.html do
          flash[:notice] = "Feature flag '#{flag_name}' updated successfully"
          redirect_to action: :feature_flags
        end
        format.json do
          render json: {
            success: true,
            flag: FeatureFlagService.instance.get_flag(flag_name)
          }
        end
      end
    end

    def circuit_breaker_status
      client = SpringBootClient.instance

      respond_to do |format|
        format.json do
          render json: {
            circuit_open: client.circuit_open?,
            spring_boot_healthy: client.healthy?
          }
        end
      end
    end

    def reset_circuit_breaker
      SpringBootClient.instance.instance_variable_get(:@circuit_breaker).reset!

      respond_to do |format|
        format.html do
          flash[:notice] = 'Circuit breaker reset successfully'
          redirect_to action: :integration_status
        end
        format.json { render json: { success: true } }
      end
    end

    def shadow_mode_metrics
      metrics = ShadowModeMetrics.instance.stats

      respond_to do |format|
        format.html
        format.json do
          render json: {
            shadow_mode: {
              metrics: metrics,
              status: metrics[:threshold_exceeded] ? 'warning' : 'healthy',
              recommendation: shadow_mode_recommendation(metrics)
            }
          }
        end
      end
    end

    def reset_shadow_mode_metrics
      ShadowModeMetrics.instance.reset!

      respond_to do |format|
        format.html do
          flash[:notice] = 'Shadow mode metrics reset successfully'
          redirect_to action: :shadow_mode_metrics
        end
        format.json { render json: { success: true } }
      end
    end

    private

    def shadow_mode_recommendation(metrics)
      if metrics[:total_comparisons] < 100
        'Insufficient data - continue shadow mode testing'
      elsif metrics[:threshold_exceeded]
        'Mismatch rate exceeds threshold - investigate differences before canary rollout'
      elsif metrics[:mismatch_rate] < 0.001
        'Ready for canary rollout at 5%'
      elsif metrics[:mismatch_rate] < 0.01
        'Consider investigating remaining mismatches before canary rollout'
      else
        'Continue shadow mode testing - mismatch rate too high'
      end
    end
  end
end
