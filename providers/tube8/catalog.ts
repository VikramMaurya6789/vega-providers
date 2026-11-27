import { Catalog } from "../types";

export const catalog: Catalog[] = [
  { title: "Home", filter: "home" },
  { title: "Newest", filter: "newest" },
];

export const genres: Catalog[] = [
  "amateur",
  "anal",
  "asian",
  "bigdick",
  "bigtits",
  "blonde",
  "blowjob",
  "bondage",
  "compilation",
  "creampie",
  "doublepenetration",
  "ebony",
  "hardcore",
  "indian",
  "interracial",
  "japanese",
  "latina",
  "lesbian",
  "massage",
  "mature",
  "milf",
  "pov",
  "public",
  "redhead",
  "solo",
  "squirt",
  "teen",
  "threesome",
].map((slug) => ({
  title: slug.charAt(0).toUpperCase() + slug.slice(1),
  filter: `category:${slug}`,
}));
