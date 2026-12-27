@pilot
Feature: Native controls, legible places and uninterrupted radio

  @web @K06
  Scenario Outline: A usable web ticket
    Given the web Desk is open at <width> by <height> CSS pixels
    When I open the proposal with the keyboard
    Then the destination, reason, switch and stay actions are reachable above the dock
    And there is no horizontal page overflow or trapped scroll
    And Escape dismisses the proposal and restores focus to the trigger
    And only one global audio element exists throughout
    Examples:
      | width | height |
      | 320   | 640    |
      | 390   | 844    |
      | 768   | 1024   |
      | 1440  | 900    |

  @web @K07
  Scenario: Unsupported stream on this browser
    Given the preferred destination requires a codec with no supported playback route
    When I request the same language abroad
    Then I see a supported match or an honest no-match
    And inspecting that result does not touch the current audio source

  @android @K06
  Scenario: Back, resize and accessibility
    Given a ticket is visible on a compact Android phone with TalkBack and large text
    When the window expands and then returns to compact size
    Then the same proposal remains with readable labels and at least 48 dp action targets
    And no tune or impression is duplicated
    When I press system Back
    Then only the ticket closes and the current Media3 session remains intact

  @android @K07
  Scenario: Respect the transport owner outside the screen
    Given a detour is playing in the background
    When a car or notification action replaces the queue
    And I reopen the Desk
    Then a stale UI snapshot cannot overwrite the service queue
    And Next follows the newer queue after a cold restart

  @android @K08
  Scenario: A connected speaker cannot play the proposal
    Given the Cast receiver is active and cannot accept the proposed stream
    When I inspect a ticket
    Then the unsupported tune is unavailable with an explanation
    And the phone does not start a second player or disconnect the receiver

  @web @android @K09
  Scenario Outline: Use art and motion to show real changes
    Given the display uses "<mode>"
    When the proposal opens, connects and then starts playing
    Then the origin scene remains until the actual destination starts
    And there is one primary switch action and a persistent way back after arrival
    And place, status and time remain legible without relying on colour
    And reduced motion replaces travel animation with an immediate state change
    Examples:
      | mode  |
      | day   |
      | night |

  @web @android @K09
  Scenario: Missing art and uncertain geography
    Given there is no reliable clock, verified city or matching destination artwork
    When I open a proposal with a known station and country
    Then it shows the station and country with a neutral background
    And there is no guessed city, borrowed skyline or estimated clock
    And missing artwork never prevents tuning
