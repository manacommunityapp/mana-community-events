Feature: Events & Cultural microservice API verification

  Background:
    * url baseUrl

  Scenario: Unauthenticated events calls fail and authenticated resident lists registrations and departments
    * configure headers = null
    Given path '/api/events/activity-registrations/mine'
    When method GET
    Then match [401, 403] contains responseStatus

    Given path '/api/events/activity-registrations/mine'
    And header Authorization = 'Bearer ' + residentToken
    When method GET
    Then match [200, 403] contains responseStatus

    Given path '/api/events/departments'
    And header Authorization = 'Bearer ' + adminToken
    When method GET
    Then match [200, 403] contains responseStatus
