@pilot @K10
Feature: Know whether listeners stay without identifying them

  @web @android
  Scenario: Measure actual listening
    Given an eligible Desk visit with one proposal and a visible foreground app
    When at least half the offer is visible above the player
    And I accept, start matching audio and listen continuously for 30 seconds
    Then eligibility, impression, tune, audio start and sustained listen each count once
    And no event contains station, identity, prompt, city, time zone or history
    And a re-render or rotation cannot repeat that visit's events

  @web @android
  Scenario Outline: No credit for an interrupted listen
    Given I reached 29 seconds after starting the selected station
    When "<interruption>" happens
    Then no sustained listen is counted for those seconds
    And an unrelated automatic fallback cannot complete that listen
    Examples:
      | interruption    |
      | pause           |
      | buffering       |
      | switch station  |
      | stream error    |

  @web @android
  Scenario: Opt out and missing evidence
    Given tracking is disabled by the platform preference or web Do Not Track
    When I complete a trip
    Then no measurement leaves the device
    And the trip still works
    And an unavailable measurement source is reported as unknown

  @server
  Scenario: Separate variants without changing existing reporting
    Given the original Desk recommendation counters exist
    When an allowed pilot event arrives for one platform and variant
    Then the original counters are not double counted
    And invalid dimensions or free text are rejected without storing the payload
    And the report compares sustained listens per eligible visit within each platform
