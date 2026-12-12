/**
 * The real router with the trial switch off and on, over questions not used to
 * choose the 0.5 cut-off. Same keys and cost note as decisions-compare.ts.
 *   npx vite-node --config vitest.config.ts scripts/poc/second-opinion-eval.ts
 */
import { classifyKeeperQuestion } from "~/services/keeper/jev.server";

const CASES: Array<[string, string]> = [
  ["whose voice is this", "artist"], ["is this a band or one person", "artist"], ["aara ee paadunne", "artist"], ["do you know the vocalist", "artist"],
  ["got a name for what's playing", "track"], ["I love this one, what is it", "track"], ["paatinte peru enthaanu", "track"], ["which film is this from", "track"],
  ["I can't tell what they're saying, what is it", "language"], ["ithu ethu bhasha", "language"], ["do they ever talk in English", "language"], ["sounds like Arabic, is it", "language"],
  ["is it late there", "city"], ["are people asleep over there right now", "city"], ["avide ippo raathriyaano", "city"], ["which part of the world is this", "city"],
  ["who runs this channel", "station"], ["is the audio quality any good", "station"], ["what kind of music do they usually play", "station"], ["ee station eethaanu", "station"],
  ["show me a place where people are waking up", "hour_hop"], ["this is boring, move on", "hour_hop"], ["raathri ulla oru sthalathu kondupokaamo", "hour_hop"], ["play me another city", "hour_hop"],
  ["how do I cook biryani", "off_topic"], ["what's the price of gold", "off_topic"], ["fix my resume", "off_topic"], ["tell me a joke", "off_topic"],
  ["hello", "unknown"], ["and then", "unknown"], ["nice", "unknown"], ["what about it", "unknown"],
];

const base = { TYPESAFE_API_KEY: process.env.TYPESAFE_API_KEY, GEMINI_API_KEY: process.env.GEMINI_API_KEY };
const totals = { off: 0, on: 0, asked: 0 };
for (const [question, want] of CASES) {
  const off = await classifyKeeperQuestion(question, { env: base as unknown as NodeJS.ProcessEnv });
  const on = await classifyKeeperQuestion(question, { env: { ...base, KEEPER_SECOND_OPINION: "1" } as unknown as NodeJS.ProcessEnv });
  totals.off += Number(off.intent === want);
  totals.on += Number(on.intent === want);
  totals.asked += Number(on.source === "gemini");
  if (off.intent !== want || on.intent !== want)
    console.log(`${question} | want ${want} | off ${off.intent} (${off.confidence?.toFixed(2)}) | on ${on.intent} [${on.source}]`);
  await new Promise((done) => setTimeout(done, 1200));
}
console.log(`right of ${CASES.length}: off ${totals.off}, on ${totals.on}; Gemini's answer used ${totals.asked} times`);
