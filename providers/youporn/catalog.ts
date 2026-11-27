import { Catalog } from "../types";

export const catalog: Catalog[] = [
  { title: "Home", filter: "home" },
  { title: "Recommended", filter: "recommended" },
  { title: "Most Viewed", filter: "most_viewed" },
  { title: "Top Rated", filter: "top_rated" },
  { title: "Most Favorited", filter: "most_favorited" },
];

export const genres: Catalog[] = [
  "amateur",
  "anal",
  "asian",
  "bbw",
  "bigtits",
  "bigdick",
  "blonde",
  "blowjob",
  "bondage",
  "creampie",
  "doublepenetration",
  "ebony",
  "gangbang",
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
