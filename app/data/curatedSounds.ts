/**
 * The sounds the offline labels don't separate: Country, Metal, Latin, Punk,
 * Christian and Trance. Each is a hand-picked list of Radio Browser stations, found
 * by the directory's own tags, every stream checked to play when picked, and
 * spread across countries. Which of them are live is read again from Radio
 * Browser's last check on every load (see curatedSounds.server.ts), so a
 * station that goes quiet drops out of its sky by itself.
 */
export type CuratedFamily = "country" | "metal" | "latin" | "punk" | "christian" | "trance";

export const CURATED_SOUNDS: Readonly<Record<CuratedFamily, readonly string[]>> = {
  // US, Brazil, Norway, Germany, Canada.
  country: [
    "00bc4f1d-050c-49ae-bc42-a8aaa5d0ff5b",
    "386941dd-f125-4268-83d6-e137ceb15daa",
    "f4896119-5e73-42be-8c07-bc1e7e79e815",
    "ffe33802-6417-11e9-a622-52543be04c81",
    "66a56e8f-8050-4025-9dc7-23d42b869234",
    "280813fd-1b92-432b-bbd7-e8f297e440c0",
    "88ec6e1f-f720-432f-a3eb-5cd504d51f07",
    "bcea8170-f532-4c0e-990b-fc9eea6c9e0e",
    "811852ec-3a93-11e9-9b4e-52543be04c81",
    "5c8c2cdd-1037-4895-b400-9df7ac04461d",
    "345caf58-58d0-43da-8903-5b3af45b5f9d",
    "d0823979-3e98-4d12-a5f6-3a995ec0e52f",
  ],
  // US, Brazil, Germany, Bulgaria, France, Canada, Belgium, Portugal.
  metal: [
    "960de41d-0601-11e8-ae97-52543be04c81",
    "4340f942-c877-4b60-9d2e-e628db62f761",
    "c2a05b77-3a27-48cb-9e39-6139c3045fd0",
    "51408d80-4b67-40e0-9617-671759799c2b",
    "75b6b22f-f4b7-43ae-aa73-96a7b47eeb4f",
    "9618ac6b-0601-11e8-ae97-52543be04c81",
    "a236979e-d4e5-4b42-9321-99c617b9e65c",
    "6010ee2f-c88e-4ee6-a2a1-1c1526cc48ca",
    "daa600d2-3d8d-4e7b-9974-90b5be49b40e",
    "b05bc526-0822-4a8d-9e86-e0b19f119f30",
  ],
  // Spain, Mexico, Colombia, Chile, Dominican Republic, France, US, Ecuador.
  latin: [
    "008d16b7-82ad-4ce8-a794-72beaa2579fa",
    "1d4d7e90-fe9b-413a-9dda-f3aa507a848c",
    "bb03737b-2116-42c3-ae23-81de72bbf729",
    "95adc04f-2a0d-4ae4-b3ce-572c8ace6513",
    "f38e0b56-b989-4dc8-a724-d3ad890a5762",
    "c29e907a-641c-4ad2-bb6a-aa50b2a1126a",
    "bb4c2226-6ccd-4470-b8b3-d6ba0f9ac353",
    "85ca501c-db5f-4b43-993e-699d2642b4ee",
    "cef931e0-849d-4f55-a150-67fb82e44b31",
    "335fb1c9-b8cd-44c6-832c-84f70bc7d7d3",
  ],
  // US, Canada, Philippines, Spain, Germany, Sweden, UK, Israel.
  punk: [
    "50071895-eda0-407d-ac37-08b4c157e1d7",
    "6c3a79d6-2315-44c8-81df-f8aa5a7458cd",
    "cb4d6207-c66f-4d8f-ae93-778eea40ad36",
    "9b198e36-57eb-4107-8412-97221333f531",
    "a1f18162-da2b-419e-9e86-72a81e508a40",
    "7a30b1de-88ab-48ef-a797-1f9b3c80dd5d",
    "62ef2552-35e9-433a-b747-efdae52bfe4f",
    "e77ab056-eda4-4438-8e0f-6e8522e75343",
  ],
  // US, Nigeria, South Korea, Madagascar, Brazil, Ethiopia, US Virgin Islands.
  christian: [
    "96147f07-0601-11e8-ae97-52543be04c81",
    "960cfee5-0601-11e8-ae97-52543be04c81",
    "8342bb1a-25c7-4f6a-89bf-b1ec33703762",
    "0bed2842-34a8-44aa-b6e2-2c08cd4a16e3",
    "9b8512b7-436d-4da8-8777-633ad9b6671f",
    "abe69451-46d7-405f-b775-84562e809ac8",
    "3765672e-9137-448d-ad49-d7feb6cfc314",
    "ce7d2197-eca5-4188-b8d2-c550992160e5",
    "c948ef44-10f7-49a9-a188-cac6f27220e4",
    "3cbdfe76-5da4-41e9-9f32-86a242355a45",
  ],
  // Germany, Hungary, Serbia, UK, Russia, Netherlands, US.
  trance: [
    "57a27605-e80a-499c-b1a2-aca15a4ce92e", // Technolovers TRANCE
    "00c4c0c7-bf13-4a8b-b14f-05f9e5a4a116", // Technolovers VOCAL TRANCE
    "653ea243-f587-4671-9066-5dae325656e4", // Skyline EFM Hard Trance
    "1dac2b7d-2df4-435e-a67e-6b98fa5ce5c3", // HBR1 I.D.M. Tranceponder
    "3280e71c-1df9-4805-98f3-9a5d60d5d5e7", // RadiOzora Trance
    "8ccccd58-1053-4e05-aa7a-daaa41336b87", // Mugadavanje (psytrance)
    "457a05d0-bad4-4fb3-80e2-481eb359113c", // HearMe trance
    "64457ff3-73b7-473f-a79a-1985219fa221", // Armin van Buuren (Record)
    "875d58f7-8fdd-4324-92e4-0caddb5f3711", // Techno Trance Techtrance
    "af6f51b1-0ca9-11ea-a87e-52543be04c81", // Intense Radio We love Dance
    "828dd71a-f952-11e8-a97a-52543be04c81", // SomaFM The Trip
  ],
};

/** The family a curated station belongs to, or null when it isn't one. */
export function curatedFamilyOf(uuid: string): CuratedFamily | null {
  for (const [family, uuids] of Object.entries(CURATED_SOUNDS) as [CuratedFamily, readonly string[]][]) {
    if (uuids.includes(uuid)) return family;
  }
  return null;
}
