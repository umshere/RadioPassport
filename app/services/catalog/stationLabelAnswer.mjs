// Shared by the offline Node job and every server-side label reader.
export function validLabelAnswer(key, answer, vocabulary) {
  if (!answer || typeof answer !== "object" || Array.isArray(answer)) return false;
  const { choice, confidence } = answer;
  if (typeof choice !== "string") return false;
  if (confidence !== null && !(Number.isFinite(confidence) && confidence >= 0 && confidence <= 1)) return false;
  if (key === "format") return Object.hasOwn(vocabulary.formats, choice);
  if (key === "family") return Object.hasOwn(vocabulary.families, choice);
  return (key === "label1" || key === "label2" || key === "label3") && vocabulary.labels.includes(choice);
}
