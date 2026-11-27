import { Catalog } from "../types";

export const catalog: Catalog[] = [
  { title: "Latest", filter: "latest" },
  { title: "Top Weekly", filter: "top-weekly" },
  { title: "Top Monthly", filter: "top-monthly" },
  { title: "Most Popular", filter: "most-popular" },
  { title: "Top Rated", filter: "top-rated" },
  { title: "Longest", filter: "longest" },
];

// Category browsing via API search query (Eporner API has no category filter)
export const genres: Catalog[] = [
  "Amateur",
  "Anal",
  "Asian",
  "Big Tits",
  "Blonde",
  "Blowjob",
  "Brunette",
  "Creampie",
  "Cumshot",
  "Ebony",
  "Hardcore",
  "Indian",
  "Interracial",
  "Japanese",
  "Latina",
  "Lesbian",
  "MILF",
  "Massage",
  "Mature",
  "POV",
  "Public",
  "Redhead",
  "Solo",
  "Squirt",
  "Teen",
  "Threesome",
].map((name) => ({ title: name, filter: `query:${name}` }));
