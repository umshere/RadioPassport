@web @android @pilot
Feature: Take a short detour and keep the way back
  Background:
    Given Radio Mango is playing from the middle of the ordered queue in "cases.json"
    And the Keeper is enabled and the listener has not asked for quiet

  @K05
  Scenario: A single invitation at the right moment
    Given a compatible Radio Suno proposal is available
    When Radio Mango reaches its first stamp in this visit
    Then the existing recommendation area offers one action "Show me where"
    And the invitation explains the shared language without naming a current track
    And it makes no sound, opens no sheet and takes no focus
    And ignoring or dismissing it gives no repeat invitation during this visit

  @K05
  Scenario Outline: Respect listener attention
    Given "<condition>"
    When a suggestion would normally appear
    Then no automatic suggestion is shown
    And normal listening and user-initiated browsing still work
    Examples:
      | condition                        |
      | Quiet Keeper is on               |
      | a sheet or keyboard is open      |
      | buffering or reconnecting        |
      | no compatible match              |
      | the listener is in a car surface |

  @K06
  Scenario: Inspect a ticket while continuing to listen
    When I choose "Show me where"
    Then the ticket names Kochi, Doha, Radio Suno 91.7 FM and Malayalam
    And the sample instant in "cases.json" shows 20:40 in Kochi and 18:10 in Doha
    And it labels the explanation as the Keeper's notebook
    And it offers "Listen to Radio Suno" and "Stay in Kochi"
    And Radio Mango is still playing with the original queue and stamp progress
    When I choose "Stay in Kochi"
    Then focus returns to the invoking control without a player command

  @K06
  Scenario: A direct request needs no typing lesson
    When I ask "Keep Malayalam but take me outside India" at the Desk
    Then I see the same Radio Suno proposal as the contextual invitation
    And I can open the same choice using a labelled control without typing
    And the earlier hour-hop and station fact shortcuts still work independently

  @K06
  Scenario: Ignore stale or future responses
    When I request a proposal and then manually select a different station
    And the old response arrives with an obsolete station or unknown version
    Then I see no stale ticket and the new station remains selected

  @K07
  Scenario: Confirm before switching and restore the original list
    Given the Radio Suno ticket is open
    When I double tap "Listen to Radio Suno"
    Then one tune command is sent through the existing transport
    And the destination is marked live only after matching playback starts
    And "Back to Radio Mango" becomes available
    When I return and Radio Mango audio starts
    Then the original ordered queue and selected index are restored
    And Next goes to the original following station
    And the prior stamp is preserved without granting a new stamp on return

  @K07
  Scenario: An unrelated tune supersedes the detour
    Given I have landed in Doha
    When I manually choose a new station outside this journey
    Then the transient return action is retired
    And a late detour callback cannot replace the new queue

  @K08
  Scenario: A destination fails after confirmation
    When I accept Radio Suno but its connection fails before audio starts
    Then the failed station is not marked live, stamped or counted as a successful listen
    And I can retry or explicitly return to Radio Mango with the original queue
    And no unrelated automatic tune is attributed to this ticket

  @K08
  Scenario: The return stream has gone away
    Given I am listening to Radio Suno and the saved origin is now known to be down
    When I choose "Back to Radio Mango"
    Then I see the unavailable origin and a compatible alternate when one exists
    And the app does not silently substitute a different origin or stop Radio Suno

  @K08
  Scenario: Restore a useful signal after failure
    Given the active station has failed and a compatible same-language alternate exists
    When I inspect recovery choices
    Then a single named alternate is offered with its real match reason
    And recent failures are excluded without waiting for any model
    And existing retry and nearby recovery remain available
