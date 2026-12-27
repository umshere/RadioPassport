@later
Feature: Give people a reason to come back and a story worth sharing

  @web @android @K14
  Scenario: Change only one thing at each stop
    Given the base catalog and a trip from Radio Mango to Radio Suno
    When I ask "Stay in Doha but change the language"
    Then the next proposed station is Radio Olive 106.3 FM with Hindi listed
    And I can see the reason, skip the suggestion or explicitly tune
    And returning to the start restores Radio Mango and its original queue

  @web @android @K14
  Scenario: A short trip has fewer stops than requested
    Given only one admissible destination remains
    When I request a three-stop journey
    Then I see the available stop without duplicates or invented stations
    And no timer advances playback

  @web @android @K15
  Scenario: A private monthly postcard
    Given I opted into dated memory for only the second half of a month
    When I open that month's postcard
    Then only recorded listening is represented and the partial period is labelled
    And no listening time is estimated from heart counts or stamps
    And the postcard is rendered locally and remains private by default

  @web @android @K15
  Scenario: No history
    Given the month has no eligible records
    When I open the passport
    Then there is no invented retrospective or prompt to preserve a streak

  @web @android @server @K16
  Scenario: Share only selected stops
    Given I have a private postcard with three stations
    When I select two stations and preview sharing
    Then the preview shows exactly those stops without listen dates, durations or identity
    And cancelling shares nothing
    When I explicitly share and a friend opens the link
    Then the friend can choose a still available station without autoplay or sign-in
    And old single-station ticket links still work

  @server @K17
  Scenario Outline: Optional prose has a bounded fallback
    Given a versioned set of verified evidence and a reviewed template
    When the configured writing model returns "<result>"
    Then the original grounded template remains usable without interrupting playback
    And no new artist, song, event or station is inferred
    Examples:
      | result                 |
      | invalid JSON           |
      | unsupported parameter  |
      | timeout                |
      | uncited on-air claim   |
      | quota exhausted        |

  @web @android @K18
  Scenario: A useful first visit
    Given no station or history is selected
    When the Hall has a verified place and reliable clock
    Then one named station and a short local-time invitation accompany the primary play action
    And tapping it starts that station using the existing transport
    And a cold start alone creates no sound, onboarding barrier or location prompt

  @web @android @server @K19
  Scenario: Conditions and events are evidence, never promises
    Given I explicitly request a city with rain or a local festival
    When a fresh allowed source matches the place and its actual time window
    Then the Keeper labels the source, observation time and relevant place
    And offers a matching station without implying it covers the event

  @web @android @server @K19
  Scenario: No evidence or funding for live context
    Given external lookup is disabled, over budget or stale
    When I request a place with rain
    Then no weather claim is shown
    And I can choose a regular place search without silently dropping the condition
