# frozen_string_literal: true

module Integration
  class ShadowModeMetrics
    include Singleton

    METRICS_WINDOW_SECONDS = 3600
    MISMATCH_RATE_THRESHOLD = 0.01

    def initialize
      @mutex = Mutex.new
      @metrics = {
        total_comparisons: 0,
        matches: 0,
        mismatches: 0,
        errors: 0,
        response_times: { rails: [], spring: [] },
        mismatch_types: Hash.new(0),
        hourly_buckets: {}
      }
      @start_time = Time.current
    end

    def record_comparison(match:, rails_duration_ms:, spring_duration_ms:, differences: [], correlation_id: nil)
      @mutex.synchronize do
        @metrics[:total_comparisons] += 1

        if match
          @metrics[:matches] += 1
        else
          @metrics[:mismatches] += 1
          differences.each do |diff|
            @metrics[:mismatch_types][diff[:type]] += 1
          end
        end

        @metrics[:response_times][:rails] << rails_duration_ms
        @metrics[:response_times][:spring] << spring_duration_ms

        trim_response_times

        bucket_key = Time.current.beginning_of_hour.to_i
        @metrics[:hourly_buckets][bucket_key] ||= { matches: 0, mismatches: 0 }
        if match
          @metrics[:hourly_buckets][bucket_key][:matches] += 1
        else
          @metrics[:hourly_buckets][bucket_key][:mismatches] += 1
        end

        cleanup_old_buckets
      end

      log_comparison_metric(match, differences, correlation_id)
    end

    def record_shadow_error(error_class:, error_message:, correlation_id: nil)
      @mutex.synchronize do
        @metrics[:errors] += 1
      end

      log_shadow_error(error_class, error_message, correlation_id)
    end

    def mismatch_rate
      @mutex.synchronize do
        return 0.0 if @metrics[:total_comparisons].zero?

        @metrics[:mismatches].to_f / @metrics[:total_comparisons]
      end
    end

    def current_hour_mismatch_rate
      @mutex.synchronize do
        bucket_key = Time.current.beginning_of_hour.to_i
        bucket = @metrics[:hourly_buckets][bucket_key]
        return 0.0 unless bucket

        total = bucket[:matches] + bucket[:mismatches]
        return 0.0 if total.zero?

        bucket[:mismatches].to_f / total
      end
    end

    def mismatch_rate_exceeds_threshold?
      current_hour_mismatch_rate > MISMATCH_RATE_THRESHOLD
    end

    def response_time_comparison
      @mutex.synchronize do
        rails_times = @metrics[:response_times][:rails]
        spring_times = @metrics[:response_times][:spring]

        {
          rails: calculate_percentiles(rails_times),
          spring: calculate_percentiles(spring_times),
          sample_size: rails_times.length
        }
      end
    end

    def stats
      @mutex.synchronize do
        {
          total_comparisons: @metrics[:total_comparisons],
          matches: @metrics[:matches],
          mismatches: @metrics[:mismatches],
          errors: @metrics[:errors],
          mismatch_rate: mismatch_rate_internal,
          current_hour_mismatch_rate: current_hour_mismatch_rate_internal,
          mismatch_rate_threshold: MISMATCH_RATE_THRESHOLD,
          threshold_exceeded: mismatch_rate_exceeds_threshold_internal?,
          mismatch_types: @metrics[:mismatch_types].dup,
          response_times: response_time_comparison_internal,
          uptime_seconds: (Time.current - @start_time).to_i
        }
      end
    end

    def reset!
      @mutex.synchronize do
        @metrics = {
          total_comparisons: 0,
          matches: 0,
          mismatches: 0,
          errors: 0,
          response_times: { rails: [], spring: [] },
          mismatch_types: Hash.new(0),
          hourly_buckets: {}
        }
        @start_time = Time.current
      end

      log_metrics_reset
    end

    private

    def mismatch_rate_internal
      return 0.0 if @metrics[:total_comparisons].zero?

      @metrics[:mismatches].to_f / @metrics[:total_comparisons]
    end

    def current_hour_mismatch_rate_internal
      bucket_key = Time.current.beginning_of_hour.to_i
      bucket = @metrics[:hourly_buckets][bucket_key]
      return 0.0 unless bucket

      total = bucket[:matches] + bucket[:mismatches]
      return 0.0 if total.zero?

      bucket[:mismatches].to_f / total
    end

    def mismatch_rate_exceeds_threshold_internal?
      current_hour_mismatch_rate_internal > MISMATCH_RATE_THRESHOLD
    end

    def response_time_comparison_internal
      rails_times = @metrics[:response_times][:rails]
      spring_times = @metrics[:response_times][:spring]

      {
        rails: calculate_percentiles(rails_times),
        spring: calculate_percentiles(spring_times),
        sample_size: rails_times.length
      }
    end

    def calculate_percentiles(times)
      return { p50: 0, p90: 0, p95: 0, p99: 0, avg: 0 } if times.empty?

      sorted = times.sort
      {
        p50: percentile(sorted, 50),
        p90: percentile(sorted, 90),
        p95: percentile(sorted, 95),
        p99: percentile(sorted, 99),
        avg: (sorted.sum / sorted.length.to_f).round(2)
      }
    end

    def percentile(sorted_array, percentile)
      return 0 if sorted_array.empty?

      index = (percentile / 100.0 * (sorted_array.length - 1)).round
      sorted_array[index].round(2)
    end

    def trim_response_times
      max_samples = 1000
      [:rails, :spring].each do |key|
        if @metrics[:response_times][key].length > max_samples
          @metrics[:response_times][key] = @metrics[:response_times][key].last(max_samples)
        end
      end
    end

    def cleanup_old_buckets
      cutoff = (24.hours.ago).beginning_of_hour.to_i
      @metrics[:hourly_buckets].delete_if { |key, _| key < cutoff }
    end

    def log_comparison_metric(match, differences, correlation_id)
      Rails.logger.info(
        JSON.generate(
          event: 'shadow_mode_comparison_recorded',
          match: match,
          difference_count: differences.length,
          current_mismatch_rate: mismatch_rate.round(4),
          threshold_exceeded: mismatch_rate_exceeds_threshold?,
          correlation_id: correlation_id,
          timestamp: Time.current.iso8601(3)
        )
      )
    end

    def log_shadow_error(error_class, error_message, correlation_id)
      Rails.logger.error(
        JSON.generate(
          event: 'shadow_mode_error_recorded',
          error_class: error_class,
          error_message: error_message,
          total_errors: @metrics[:errors],
          correlation_id: correlation_id,
          timestamp: Time.current.iso8601(3)
        )
      )
    end

    def log_metrics_reset
      Rails.logger.info(
        JSON.generate(
          event: 'shadow_mode_metrics_reset',
          timestamp: Time.current.iso8601(3)
        )
      )
    end
  end
end
