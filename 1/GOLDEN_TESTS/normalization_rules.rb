# frozen_string_literal: true

# Normalization rules for golden master tests
# These rules ensure deterministic test results by normalizing nondeterministic fields

module GoldenMasterNormalization
  # Normalize a JSON response body for snapshot comparison
  def self.normalize_response(json_string)
    data = JSON.parse(json_string)
    normalize_data(data)
    JSON.pretty_generate(data)
  end

  # Normalize a hash or array recursively
  def self.normalize_data(data)
    case data
    when Hash
      normalize_hash(data)
    when Array
      data.each { |item| normalize_data(item) }
    end
    data
  end

  # Normalize hash fields
  def self.normalize_hash(hash)
    # Normalize ID fields (auto-generated)
    if hash.key?('id') && hash['id'].is_a?(Integer)
      hash['id'] = '<ID>'
    end

    # Normalize timestamp fields
    %w[created_on updated_on].each do |field|
      if hash.key?(field)
        hash[field] = '<TIMESTAMP>'
      end
    end

    # Normalize nested objects
    hash.each_value do |value|
      normalize_data(value)
    end

    hash
  end

  # Normalize Location header (contains auto-generated ID)
  def self.normalize_location_header(location)
    return nil if location.nil?

    location.gsub(%r{/time_entries/\d+}, '/time_entries/<ID>')
  end

  # Normalize response headers
  def self.normalize_headers(headers)
    normalized = headers.dup
    if normalized['Location']
      normalized['Location'] = normalize_location_header(normalized['Location'])
    end
    normalized
  end

  # Sort array of time entries by a stable key for deterministic ordering
  def self.sort_time_entries(entries)
    entries.sort_by { |e| [e['spent_on'] || '', e['id'] || 0] }
  end

  # Create a normalized snapshot from a response
  def self.create_snapshot(test_name:, request:, response:)
    normalized_body = if response[:body].present?
                        normalize_response(response[:body])
                      else
                        nil
                      end

    {
      test_name: test_name,
      request: {
        method: request[:method],
        path: request[:path],
        headers: request[:headers] || {},
        body: request[:body] || {}
      },
      response: {
        status: response[:status],
        headers: normalize_headers(response[:headers] || {}),
        body: normalized_body ? JSON.parse(normalized_body) : nil
      }
    }
  end
end
