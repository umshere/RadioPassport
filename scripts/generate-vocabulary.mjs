import { mkdir, readFile, writeFile } from "node:fs/promises";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { renderVocabularyKotlin } from "./vocabularyKotlin.mjs";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "..");
const source = JSON.parse(await readFile(resolve(root, "app/data/vocabulary.json"), "utf8"));
const destination = resolve(root, "android/app/src/main/kotlin/com/elsewheremusic/app/data/Vocabulary.kt");
await mkdir(dirname(destination), { recursive: true });
await writeFile(destination, renderVocabularyKotlin(source));
console.log(`Generated ${destination}`);
