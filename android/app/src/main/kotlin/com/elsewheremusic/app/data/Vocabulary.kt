// Generated from app/data/vocabulary.json by scripts/generate-vocabulary.mjs. Do not edit.
package com.elsewheremusic.app.data

data class Sound(val slug: String, val name: String, val family: String, val aliases: List<String>, val subgenres: Map<String, List<String>>)
data class Hour(val bucket: String, val phrase: String, val start: Int, val end: Int, val aliases: List<String>)

object Vocabulary {
    val sounds = listOf(
        Sound("pop", "Pop", "pop", listOf("popular music"), mapOf("Synth-pop" to listOf("synthpop"), "Indie pop" to listOf("indie pop"), "K-pop" to listOf("k-pop"), "Power pop" to listOf("power pop"))),
        Sound("rock", "Rock", "rock", listOf(), mapOf("Classic rock" to listOf("classic rock"), "Indie rock" to listOf("indie rock"), "Hard rock" to listOf("hard rock"), "Progressive rock" to listOf("progressive rock"), "Alternative rock" to listOf("alternative rock"))),
        Sound("electronic", "Electronic and dance", "electronic_dance", listOf("edm", "dance"), mapOf("House" to listOf("house"), "Techno" to listOf("techno"), "Ambient" to listOf("ambient"), "Drum and bass" to listOf("drum and bass"), "Downtempo" to listOf("downtempo"))),
        Sound("jazz", "Jazz and blues", "jazz", listOf("blues"), mapOf("Smooth jazz" to listOf("smooth jazz"), "Bebop" to listOf("bebop"), "Swing" to listOf("swing"), "Jazz fusion" to listOf("jazz fusion"), "Blues" to listOf("blues"))),
        Sound("hiphop-rnb", "Hip-hop and R&B", "hiphop_rnb", listOf("hip hop", "hiphop", "rap", "r&b", "rnb"), mapOf("Old school hip-hop" to listOf("old school hip hop"), "Underground hip-hop" to listOf("underground hip hop"), "Trap" to listOf("trap"), "R&B" to listOf("rnb", "r&b"), "Neo soul" to listOf("neo soul"))),
        Sound("oldies", "Oldies and past hits", "oldies_hits", listOf("oldies and past hits"), mapOf("’60s hits" to listOf("60s"), "’70s hits" to listOf("70s"), "’80s hits" to listOf("80s"), "’90s hits" to listOf("90s"), "Disco" to listOf("disco"))),
        Sound("classical", "Classical", "classical", listOf(), mapOf("Baroque" to listOf("baroque"), "Opera" to listOf("opera"), "Chamber music" to listOf("chamber music"), "Contemporary classical" to listOf("contemporary classical"))),
        Sound("folk", "Folk and regional", "folk_traditional", listOf("folk and regional"), mapOf("Celtic" to listOf("celtic"), "Traditional folk" to listOf("traditional folk"), "Singer-songwriter" to listOf("singer-songwriter"), "Folk rock" to listOf("folk rock"))),
        Sound("film", "Film songs and soundtracks", "film_soundtrack", listOf("film", "soundtracks", "bollywood"), mapOf("Bollywood" to listOf("bollywood"), "Film scores" to listOf("film score", "film music"), "Game soundtracks" to listOf("video game music"), "Show tunes" to listOf("show tunes"))),
        Sound("eclectic", "A bit of everything", "eclectic", listOf("eclectic"), mapOf("Freeform radio" to listOf("freeform"), "World music" to listOf("world music"), "Experimental" to listOf("experimental"), "Variety music" to listOf("variety music"))),
        Sound("country", "Country", "country", listOf(), mapOf("Classic country" to listOf("classic country"), "Bluegrass" to listOf("bluegrass"), "Americana" to listOf("americana"), "Country rock" to listOf("country rock"))),
        Sound("metal", "Metal", "metal", listOf(), mapOf("Heavy metal" to listOf("heavy metal"), "Thrash metal" to listOf("thrash metal"), "Death metal" to listOf("death metal"), "Black metal" to listOf("black metal"), "Power metal" to listOf("power metal"))),
        Sound("latin", "Latin", "latin", listOf(), mapOf("Salsa" to listOf("salsa"), "Bachata" to listOf("bachata"), "Reggaeton" to listOf("reggaeton"), "Cumbia" to listOf("cumbia"), "Merengue" to listOf("merengue"))),
        Sound("punk", "Punk", "punk", listOf(), mapOf("Punk rock" to listOf("punk rock"), "Pop punk" to listOf("pop punk"), "Hardcore punk" to listOf("hardcore punk"), "Post-punk" to listOf("post-punk", "post punk"))),
        Sound("christian", "Christian and gospel", "christian", listOf("gospel"), mapOf("Gospel" to listOf("gospel"), "Worship" to listOf("worship"), "Christian rock" to listOf("christian rock"), "Christian hip-hop" to listOf("christian hip hop"))),
        Sound("trance", "Trance", "trance", listOf(), mapOf("Psytrance" to listOf("psytrance", "psy trance"), "Goa trance" to listOf("goa trance", "goa"), "Vocal trance" to listOf("vocal trance"), "Uplifting trance" to listOf("uplifting trance"), "Progressive trance" to listOf("progressive trance"), "Hard trance" to listOf("hard trance")))
    )
    val hours = listOf(
        Hour("Night", "Late night", 21, 5, listOf("night", "late night")),
        Hour("Dawn", "Breakfast", 5, 9, listOf("dawn", "breakfast", "morning")),
        Hour("Midday", "Lunch", 9, 17, listOf("midday", "lunch", "afternoon")),
        Hour("Dusk", "Evening", 17, 21, listOf("dusk", "evening"))
    )
}
