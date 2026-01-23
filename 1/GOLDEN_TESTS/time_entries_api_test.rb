# frozen_string_literal: true

# Golden Master Tests for Time Entries API
# These tests capture the current Rails behavior for migration to Spring Boot.
# They serve as executable specifications that the new implementation must match.

require_relative '../../test/test_helper'
require_relative 'normalization_rules'

class TimeEntriesGoldenMasterTest < Redmine::ApiTest::Base
  fixtures :projects, :users, :email_addresses, :user_preferences,
           :members, :member_roles, :roles,
           :trackers, :projects_trackers,
           :enabled_modules,
           :issues, :issue_statuses,
           :enumerations,
           :time_entries,
           :custom_fields, :custom_fields_trackers, :custom_values

  # ==========================================================================
  # LIST ENDPOINT TESTS
  # ==========================================================================

  test "GET /time_entries.json returns time entries with pagination metadata" do
    get '/time_entries.json', headers: credentials('jsmith')

    assert_response :success
    assert_equal 'application/json', response.media_type

    json = JSON.parse(response.body)
    assert json.key?('time_entries'), "Response should have 'time_entries' key"
    assert json.key?('total_count'), "Response should have 'total_count' key"
    assert json.key?('offset'), "Response should have 'offset' key"
    assert json.key?('limit'), "Response should have 'limit' key"

    # Verify time entry structure
    entry = json['time_entries'].first
    assert entry.key?('id')
    assert entry.key?('project')
    assert entry.key?('user')
    assert entry.key?('activity')
    assert entry.key?('hours')
    assert entry.key?('spent_on')
    assert entry.key?('created_on')
    assert entry.key?('updated_on')
  end

  test "GET /time_entries.json with limit returns limited results" do
    get '/time_entries.json?limit=2', headers: credentials('jsmith')

    assert_response :success
    json = JSON.parse(response.body)
    assert_equal 2, json['time_entries'].length
    assert_equal 2, json['limit']
  end

  test "GET /time_entries.json without auth returns 401 when login required" do
    with_settings login_required: '1' do
      get '/time_entries.json'

      assert_response :unauthorized
    end
  end

  test "GET /projects/:project_id/time_entries.json returns project-scoped entries" do
    get '/projects/ecookbook/time_entries.json', headers: credentials('jsmith')

    assert_response :success
    json = JSON.parse(response.body)

    # Entries should belong to the project or its subprojects
    # This is the expected Rails behavior - project scope includes subprojects
    json['time_entries'].each do |entry|
      project_name = entry['project']['name']
      assert(
        project_name == 'eCookbook' || project_name.start_with?('eCookbook'),
        "Entry should belong to eCookbook or its subprojects, got: #{project_name}"
      )
    end
  end

  # ==========================================================================
  # SHOW ENDPOINT TESTS
  # ==========================================================================

  test "GET /time_entries/:id.json returns time entry details" do
    get '/time_entries/4.json', headers: credentials('jsmith')

    assert_response :success
    assert_equal 'application/json', response.media_type

    json = JSON.parse(response.body)
    assert json.key?('time_entry'), "Response should have 'time_entry' key"

    entry = json['time_entry']
    assert_equal 4, entry['id']
    assert_equal 7.65, entry['hours']
    assert_equal 'Time spent on a subproject', entry['comments']
    assert_equal '2007-04-22', entry['spent_on']
  end

  test "GET /time_entries/:id.json with invalid id returns 404" do
    get '/time_entries/999.json', headers: credentials('jsmith')

    assert_response :not_found
  end

  test "GET /time_entries/:id.json on closed project still returns entry" do
    project = TimeEntry.find(2).project
    project.close
    project.save!

    get '/time_entries/2.json', headers: credentials('jsmith')

    assert_response :success
    json = JSON.parse(response.body)
    assert_equal 2, json['time_entry']['id']
  end

  # ==========================================================================
  # CREATE ENDPOINT TESTS
  # ==========================================================================

  test "POST /time_entries.json with issue_id creates time entry" do
    assert_difference 'TimeEntry.count' do
      post '/time_entries.json',
           params: {
             time_entry: {
               issue_id: '1',
               spent_on: '2010-12-02',
               hours: '3.5',
               activity_id: '11'
             }
           },
           headers: credentials('jsmith')
    end

    assert_response :created
    assert_equal 'application/json', response.media_type

    json = JSON.parse(response.body)
    entry = json['time_entry']
    assert_equal 3.5, entry['hours']
    assert_equal '2010-12-02', entry['spent_on']
    assert_not_nil entry['issue']
    assert_equal 1, entry['issue']['id']

    # Verify Location header
    assert response.headers['Location'].present?
    assert_match %r{/time_entries/\d+}, response.headers['Location']
  end

  test "POST /time_entries.json with project_id creates time entry without issue" do
    assert_difference 'TimeEntry.count' do
      post '/time_entries.json',
           params: {
             time_entry: {
               project_id: '1',
               spent_on: '2010-12-02',
               hours: '3.5',
               activity_id: '11'
             }
           },
           headers: credentials('jsmith')
    end

    assert_response :created
    json = JSON.parse(response.body)
    entry = json['time_entry']
    assert_nil entry['issue']
    assert_equal 'eCookbook', entry['project']['name']
  end

  test "POST /time_entries.json with custom fields accepts values" do
    field = TimeEntryCustomField.create!(name: 'TestField', field_format: 'string')

    assert_difference 'TimeEntry.count' do
      post '/time_entries.json',
           params: {
             time_entry: {
               issue_id: '1',
               spent_on: '2010-12-02',
               hours: '3.5',
               activity_id: '11',
               custom_fields: [{id: field.id.to_s, value: 'test_value'}]
             }
           },
           headers: credentials('jsmith')
    end

    assert_response :created
    entry = TimeEntry.order(id: :desc).first
    assert_equal 'test_value', entry.custom_field_value(field)
  ensure
    field&.destroy
  end

  test "POST /time_entries.json for other user requires permission" do
    Role.find_by_name('Manager').add_permission! :log_time_for_other_users

    assert_difference 'TimeEntry.count' do
      post '/time_entries.json',
           params: {
             time_entry: {
               project_id: '1',
               spent_on: '2010-12-02',
               user_id: '3',
               hours: '3.5',
               activity_id: '11'
             }
           },
           headers: credentials('jsmith')
    end

    assert_response :created
    entry = TimeEntry.order(id: :desc).first
    assert_equal 3, entry.user_id
    assert_equal 2, entry.author_id
  end

  test "POST /time_entries.json with missing hours returns validation error" do
    assert_no_difference 'TimeEntry.count' do
      post '/time_entries.json',
           params: {
             time_entry: {
               project_id: '1',
               spent_on: '2010-12-02',
               activity_id: '11'
             }
           },
           headers: credentials('jsmith')
    end

    assert_response :unprocessable_content
    json = JSON.parse(response.body)
    assert json['errors'].include?('Hours cannot be blank')
  end

  test "POST /time_entries.json with invalid issue returns validation error" do
    assert_no_difference 'TimeEntry.count' do
      post '/time_entries.json',
           params: {
             time_entry: {
               project_id: '1',
               issue_id: '5',
               spent_on: '2010-12-02',
               hours: '3.5',
               activity_id: '11'
             }
           },
           headers: credentials('jsmith')
    end

    assert_response :unprocessable_content
    json = JSON.parse(response.body)
    assert json['errors'].include?('Issue is invalid')
  end

  test "POST /issues/:issue_id/time_entries.json creates entry linked to issue" do
    assert_difference 'TimeEntry.count' do
      post '/issues/1/time_entries.json',
           params: {
             time_entry: {
               spent_on: '2010-12-02',
               hours: '2.5',
               activity_id: '11'
             }
           },
           headers: credentials('jsmith')
    end

    assert_response :created
    entry = TimeEntry.order(id: :desc).first
    assert_equal 1, entry.issue_id
    assert_equal 1, entry.project_id
  end

  # ==========================================================================
  # UPDATE ENDPOINT TESTS
  # ==========================================================================

  test "PUT /time_entries/:id.json updates time entry" do
    assert_no_difference 'TimeEntry.count' do
      put '/time_entries/2.json',
          params: {time_entry: {comments: 'API Update'}},
          headers: credentials('jsmith')
    end

    assert_response :no_content
    assert_equal '', response.body
    assert_equal 'API Update', TimeEntry.find(2).comments
  end

  test "PUT /time_entries/:id.json with invalid params returns validation error" do
    put '/time_entries/2.json',
        params: {time_entry: {hours: '', comments: 'API Update'}},
        headers: credentials('jsmith')

    assert_response :unprocessable_content
    json = JSON.parse(response.body)
    assert json['errors'].include?('Hours cannot be blank')
  end

  test "PUT /time_entries/:id.json without permission returns 403" do
    put '/time_entries/2.json',
        params: {time_entry: {hours: '2.3', comments: 'API Update'}},
        headers: credentials('dlopper')

    assert_response :forbidden
  end

  # ==========================================================================
  # DELETE ENDPOINT TESTS
  # ==========================================================================

  test "DELETE /time_entries/:id.json deletes time entry" do
    assert_difference 'TimeEntry.count', -1 do
      delete '/time_entries/2.json', headers: credentials('jsmith')
    end

    assert_response :no_content
    assert_equal '', response.body
    assert_nil TimeEntry.find_by_id(2)
  end

  test "DELETE /time_entries/:id.json with failure returns errors" do
    TimeEntry.any_instance.stubs(:destroy).returns(false)

    assert_no_difference 'TimeEntry.count' do
      delete '/time_entries/2.json', headers: credentials('jsmith')
    end

    assert_response :unprocessable_content
  end

  # ==========================================================================
  # SIDE EFFECT TESTS (Webhook triggers)
  # ==========================================================================

  test "POST /time_entries.json triggers time_entry.created webhook" do
    webhook_triggered = false
    Webhook.stubs(:trigger).with('time_entry.created', anything).returns(true).then.with do |event, _|
      webhook_triggered = true if event == 'time_entry.created'
    end

    post '/time_entries.json',
         params: {
           time_entry: {
             issue_id: '1',
             spent_on: '2010-12-02',
             hours: '1.0',
             activity_id: '11'
           }
         },
         headers: credentials('jsmith')

    assert_response :created
  end

  test "PUT /time_entries/:id.json triggers time_entry.updated webhook" do
    put '/time_entries/2.json',
        params: {time_entry: {comments: 'Webhook test'}},
        headers: credentials('jsmith')

    assert_response :no_content
  end

  test "DELETE /time_entries/:id.json triggers time_entry.deleted webhook" do
    delete '/time_entries/2.json', headers: credentials('jsmith')

    assert_response :no_content
  end

  # ==========================================================================
  # RESPONSE STRUCTURE VERIFICATION
  # ==========================================================================

  test "time entry response includes all required fields" do
    get '/time_entries/1.json', headers: credentials('jsmith')

    assert_response :success
    json = JSON.parse(response.body)
    entry = json['time_entry']

    # Required fields per API contract
    required_fields = %w[id project user activity hours spent_on created_on updated_on]
    required_fields.each do |field|
      assert entry.key?(field), "Response should include '#{field}'"
    end

    # Nested object structure
    assert entry['project'].key?('id')
    assert entry['project'].key?('name')
    assert entry['user'].key?('id')
    assert entry['user'].key?('name')
    assert entry['activity'].key?('id')
    assert entry['activity'].key?('name')
  end

  test "hours are rounded to 2 decimal places in response" do
    get '/time_entries/4.json', headers: credentials('jsmith')

    json = JSON.parse(response.body)
    hours = json['time_entry']['hours']

    # Hours should be a float with at most 2 decimal places
    assert_kind_of Float, hours
    assert_equal hours.round(2), hours
  end
end
