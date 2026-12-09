# What the station data could become

Saved 2026-12-08 as written by Astra (gpt-6.2-astra via Codex), local file paths trimmed. Claims are not all verified.

**Build “Where else is this sound?” first.** A listener in Ghana could tap *highlife* and land on a station in Oman that lists the same tag. That connection already exists in the directory. Elsewhere can show exactly why it offered the trip, even when neither station sends a track title.

### What the files reveal

- **The directory’s richest clues are also its messiest.** Of 67,351 listings, 49,951 have tags. Splitting on commas, trimming spaces and ignoring case yielded 11,842 distinct tags. **6,142 occur on just one listing.** Keep the original wording, but check spelling and meaning before turning a rare tag into a destination.
- **A listing is not necessarily a distinct broadcast.** All 67,351 submitted URLs differ, yet 67,347 nonempty resolved URLs reduce to 66,865 distinct addresses. The reverse problem also occurs. In the **single 300-listing snapshot**, Deutschlandfunk’s MP3 and AAC feeds reported the same German discussion title.
- **A successful check has a short shelf life.** Every directory row says its last check passed. Of those checks, 63,464 were dated December 1–2. In the **single snapshot of the 300 most-played listings**, 18 probes failed, 77 succeeded without a title, and 205 returned text. Four of those 205 returned only a dash. A failed probe tells us what happened on that attempt. These files give no outage durations or directory-wide title rate.

### Three things listeners could use

| Idea | What the listener sees | Evidence and missing piece | Effort |
|---|---|---|---|
| **Where else is this sound?** | From Agoo 96.9 FM in Ghana, tap *highlife* to see SpiritFlow Sounds Radio in Oman. Each stop says “Lists highlife” and has its own play button. | Nine listings carry that exact tag across Ghana, Nigeria, the US and Oman. Verify the endpoints and review the first routes. The tag describes the station’s listing, not this minute’s music. | Small |
| **Follow a language through a third place** | Choose Arabic and French. Land in Algeria, then try a station in Comoros that lists both languages. | 3,628 listings carry multiple language codes. Of 111 listing both Arabic and French, 59 are in Algeria and three in Comoros. There are no time slots for either language, so show “lists both” until a broadcaster supplies a schedule. | Small |
| **Stay with this programme** | If a feed falters, a listener can tap a verified alternate and keep listening to the same service. | In the **single snapshot**, eight distinct non-placeholder title strings appeared on multiple listings. Deutschlandfunk’s two formats are a promising pair. Two Bollywood stations, however, both reported the same `.m4a` filename. Verify alternate feeds with the broadcaster and check repeated title changes before offering the switch. | Medium |

### The smallest ontology

Use four things: **station listing, stream endpoint, place, and label**. A station UUID identifies a directory listing. Each listing *offers* an endpoint, *lists* a place and *carries* labels of two kinds, language and tag. Preserve the raw value and its source. Two endpoints can be *verified alternatives* with supporting evidence.

Add one timestamped **observation** per metadata check. Keep the listing UUID, endpoint, check outcome, raw title or absence, and relevant headers. The supplied snapshot omits UUIDs. Matching on name, country and tags leaves **20 of its 300 rows ambiguous**. Save dated directory changes too, so a new tag, moved endpoint or changed country remains traceable. Collect metadata only. Playback stays free and listener-initiated, with no audio recording or AI on the audio path.

### Where the evidence stops

Only 24,999 listings have both coordinates. Country alone cannot place a studio in a city. Shared tags cannot establish migration or musical influence. One sweep cannot establish recurring shows, synchronized broadcasts, or which station played a song first. A blank title cannot tell us whether the listener heard speech, music or silence.


