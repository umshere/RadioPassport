@server @pilot
Feature: Make a radio request actionable without inventing a broadcast
  Background:
    Given the deterministic catalog in "cases.json"
    And Radio Mango is selected in Kochi

  @K01
  Scenario: Retain evidence and suppress weak or stale classification
    Given a source with format confidence 0.60 and a second label confidence 0.59
    When the offline job builds the station index
    Then the format is usable and the second label is absent
    And the row records the station ID, source fingerprint, model and vocabulary version
    And an unchanged rerun makes zero model calls
    And changed source tags invalidate the old label before it can be served

  @K01
  Scenario: A partial batch cannot replace the last good index
    Given one row is malformed and one call exceeds the batch allowance
    When the job would publish its candidate snapshot
    Then it reports the failures, token use and remaining allowance
    And the previous complete snapshot stays readable
    And resuming skips already verified rows

  @K02
  Scenario Outline: Route a listening request before looking up a topic
    When the listener asks "<question>"
    Then the interpretation is "<intent>"
    And the outcome is "<result>"
    And no encyclopedia request is made
    Examples:
      | question                                  | intent           | result    |
      | Keep Malayalam but take me outside India   | language_abroad  | suno      |
      | Same city, less talk                      | city_music       | no_match  |
      | Take me back                              | return           | local     |
      | What's playing?                           | existing_answer  | no_title  |

  @K02
  Scenario: City pop still works as a genre
    When the listener asks "Tell me about city pop"
    Then the existing knowledge path receives the complete topic "city pop"
    And no trip or station switch occurs

  @K02
  Scenario Outline: A bad routing response never changes stations
    Given Jev returns "<fault>"
    When the listener asks "Keep Malayalam but take me outside India"
    Then deterministic rules retain Malayalam and the exclusion of India
    And the result is a proposal with no playback side effects
    Examples:
      | fault             |
      | timeout           |
      | 402               |
      | malformed choice  |
      | low confidence    |

  @K03
  Scenario: Respect every hard condition before ranking
    Given a high-vote English station and a Malayalam station in India
    When the listener requests Malayalam outside India
    Then only Radio Suno qualifies in the base catalog
    And the reason identifies the shared language and different country
    And no line asserts a song or the amount of speech on air now

  @K03
  Scenario Outline: Remove inadmissible destinations
    Given the only otherwise eligible destination is "<condition>"
    When a proposal is requested
    Then the response is "no_match" with no destination
    And the user can explicitly choose to broaden the request
    Examples:
      | condition                       |
      | a duplicate of the source URL   |
      | recently failed                 |
      | missing its country             |
      | explicitly excluded by client   |
      | missing a trusted stream        |

  @K03
  Scenario: One meaningful clarification
    Given the source has two listed languages and no language was requested
    When the listener asks for the same language abroad
    Then show the two language choices without selecting one
    And a chosen language is preserved in the next proposal

  @K04
  Scenario Outline: Keep existing clients and providers safe
    When the journey endpoint receives "<condition>"
    Then the outcome is "<outcome>"
    And the ordinary Ask and hour-hop response shapes remain supported
    And no credentials, history or provider payloads are returned
    Examples:
      | condition                  | outcome       |
      | feature disabled           | 404           |
      | obsolete request version   | 400           |
      | invalid station ID         | 400           |
      | client-supplied stream URL | 400           |
      | oversized input            | 400           |
      | rate limit exceeded        | 429           |
      | no Jev key and known chip  | proposal      |
      | ordinary fact question     | pass_through  |

  @K04
  Scenario: A pending request is charged against the cap once
    Given one paid request remains in the shared budget
    When two workers attempt to reserve it at the same time
    Then at most one paid request is sent
    And the other uses the local rule path
    And a timed-out paid request keeps its reservation until reconciled
    And no provider is called when the budget store is unavailable
