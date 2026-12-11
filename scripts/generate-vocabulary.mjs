import { mkdir, readFile, writeFile } from "node:fs/promises";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "..");
const source = JSON.parse(await readFile(resolve(root, "app/data/vocabulary.json"), "utf8"));
const quote = (value) => JSON.stringify(value);
const sounds = source.sounds.map((sound) => {
  const subgenres = Object.entries(sound.subgenres).map(([name, tags]) => `${quote(name)} to listOf(${tags.map(quote).join(", ")})`).join(", ");
  return `        Sound(${quote(sound.slug)}, ${quote(sound.name)}, ${quote(sound.family)}, listOf(${sound.aliases.map(quote).join(", ")}), mapOf(${subgenres}))`;
}).join(",\n");
const hours = source.hours.map((hour) => `        Hour(${quote(hour.bucket)}, ${quote(hour.phrase)}, ${hour.start}, ${hour.end}, listOf(${hour.aliases.map(quote).join(", ")}))`).join(",\n");
const output = `// Generated from app/data/vocabulary.json by scripts/generate-vocabulary.mjs. Do not edit.\npackage com.elsewheremusic.app.data\n\ndata class Sound(val slug: String, val name: String, val family: String, val aliases: List<String>, val subgenres: Map<String, List<String>>)\ndata class Hour(val bucket: String, val phrase: String, val start: Int, val end: Int, val aliases: List<String>)\n\nobject Vocabulary {\n    val sounds = listOf(\n${sounds}\n    )\n    val hours = listOf(\n${hours}\n    )\n}\n`;
const destination = resolve(root, "android/app/src/main/kotlin/com/elsewheremusic/app/data/Vocabulary.kt");
await mkdir(dirname(destination), { recursive: true });
await writeFile(destination, output);
console.log(`Generated ${destination}`);
