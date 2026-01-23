# frozen_string_literal: true

module Integration
  class ResponseComparator
    IGNORED_FIELDS = %w[created_on updated_on timestamp].freeze
    FLOAT_TOLERANCE = 0.001

    class << self
      def compare(rails_result, spring_result)
        differences = []

        if rails_result.success? != spring_result.success?
          differences << {
            type: 'success_mismatch',
            rails: rails_result.success?,
            spring: spring_result.success?
          }
        end

        if rails_result.status_code != spring_result.status_code
          differences << {
            type: 'status_code_mismatch',
            rails: rails_result.status_code,
            spring: spring_result.status_code
          }
        end

        data_differences = compare_data(rails_result.data, spring_result.data)
        differences.concat(data_differences)

        differences
      end

      private

      def compare_data(rails_data, spring_data, path = '')
        differences = []

        return differences if rails_data.nil? && spring_data.nil?

        if rails_data.nil? || spring_data.nil?
          differences << {
            type: 'data_presence_mismatch',
            path: path,
            rails: rails_data.nil? ? 'nil' : 'present',
            spring: spring_data.nil? ? 'nil' : 'present'
          }
          return differences
        end

        case rails_data
        when Hash
          differences.concat(compare_hashes(rails_data, spring_data, path))
        when Array
          differences.concat(compare_arrays(rails_data, spring_data, path))
        else
          differences.concat(compare_values(rails_data, spring_data, path))
        end

        differences
      end

      def compare_hashes(rails_hash, spring_hash, path)
        differences = []

        unless spring_hash.is_a?(Hash)
          differences << {
            type: 'type_mismatch',
            path: path,
            rails_type: 'Hash',
            spring_type: spring_hash.class.name
          }
          return differences
        end

        rails_keys = normalize_keys(rails_hash)
        spring_keys = normalize_keys(spring_hash)

        all_keys = (rails_keys.keys + spring_keys.keys).uniq

        all_keys.each do |key|
          next if IGNORED_FIELDS.include?(key.to_s)

          current_path = path.empty? ? key.to_s : "#{path}.#{key}"

          rails_value = rails_keys[key]
          spring_value = spring_keys[key]

          if rails_value.nil? && !spring_value.nil?
            differences << {
              type: 'missing_in_rails',
              path: current_path,
              spring_value: spring_value
            }
          elsif !rails_value.nil? && spring_value.nil?
            differences << {
              type: 'missing_in_spring',
              path: current_path,
              rails_value: rails_value
            }
          else
            differences.concat(compare_data(rails_value, spring_value, current_path))
          end
        end

        differences
      end

      def compare_arrays(rails_array, spring_array, path)
        differences = []

        unless spring_array.is_a?(Array)
          differences << {
            type: 'type_mismatch',
            path: path,
            rails_type: 'Array',
            spring_type: spring_array.class.name
          }
          return differences
        end

        if rails_array.length != spring_array.length
          differences << {
            type: 'array_length_mismatch',
            path: path,
            rails_length: rails_array.length,
            spring_length: spring_array.length
          }
        end

        min_length = [rails_array.length, spring_array.length].min
        min_length.times do |i|
          current_path = "#{path}[#{i}]"
          differences.concat(compare_data(rails_array[i], spring_array[i], current_path))
        end

        differences
      end

      def compare_values(rails_value, spring_value, path)
        differences = []

        return differences if values_equal?(rails_value, spring_value)

        differences << {
          type: 'value_mismatch',
          path: path,
          rails_value: rails_value,
          spring_value: spring_value
        }

        differences
      end

      def values_equal?(rails_value, spring_value)
        return true if rails_value == spring_value

        if rails_value.is_a?(Numeric) && spring_value.is_a?(Numeric)
          return (rails_value.to_f - spring_value.to_f).abs < FLOAT_TOLERANCE
        end

        if rails_value.is_a?(String) && spring_value.is_a?(String)
          return rails_value.strip == spring_value.strip
        end

        false
      end

      def normalize_keys(hash)
        hash.transform_keys { |k| k.to_s.underscore.to_sym }
      end
    end
  end
end
