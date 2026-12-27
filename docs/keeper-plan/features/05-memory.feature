@web @android @personal
Feature: A Keeper with permission to remember

  @K11
  Scenario: No implicit long-term memory
    Given I have not enabled Keeper memory
    When I return from Doha and close the session
    Then there is no new persistent Keeper history
    And existing hearts, stamps, recent stations and ordinary resume still work

  @K11
  Scenario: Save only the trip I chose
    When I explicitly save the Kochi to Doha trip
    And I relaunch on the same device
    Then I can reopen its named stops without autoplay or an account
    And the saved trip contains station references and a label without a chat transcript
    And deleting it leaves independent favourites and stamps untouched

  @K11
  Scenario: Forget my listening memory
    Given I opted into dated history and saved a separate trip
    When I choose to clear and disable dated history
    Then the local history and derived suggestions are deleted across restart
    And no new dated history is recorded until I opt in again
    And my explicitly saved trip is unchanged

  @K12
  Scenario: Retrieve a real session by its local day
    Given it is Monday 14 December 2026 in Chicago
    And dated history shows two Japanese stations played on Friday 11 December in Chicago
    When I ask for "That Japanese station last Friday"
    Then I see both named matches with the recorded local times
    And selecting one rechecks availability before an explicit tune
    And no listening log is uploaded to a provider

  @K12
  Scenario: Old recents do not establish a date
    Given I only have undated recent stations
    When I request last Friday's station
    Then the Keeper says dated history is unavailable and offers Recents
    And no dates are reconstructed from list position

  @K13
  Scenario: A routine respects local time and choice
    Given I pinned "Breakfast in Kochi" for 07:00 through 09:59 Asia/Kolkata
    When it is 08:15 in Kochi and my device changes time zone
    Then the routine still offers a playable Kochi station with its local clock
    And the previous station remains available as Resume
    And nothing auto-starts, schedules an alarm or requests location access

  @K13
  Scenario: Quiet return
    Given I remove a pinned routine and enable Quiet Keeper
    When I reopen the Hall
    Then the removed routine and unsolicited greeting stay absent
    And manually opening my saved trips still works
