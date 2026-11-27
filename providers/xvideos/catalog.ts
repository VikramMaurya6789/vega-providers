import { Catalog } from "../types";

export const catalog: Catalog[] = [
  { title: "Home", filter: "home" },
  { title: "Newest", filter: "new" },
  { title: "Best of Month", filter: "best" },
  { title: "Amateur", filter: "c:Amateur-65" },
  { title: "Anal", filter: "c:Anal-12" },
  { title: "Ass", filter: "c:Ass-14" },
];

// Tag browsing (verified /tags/<slug> pattern)
export const genres: Catalog[] = [
  "amateur",
  "anal",
  "asian",
  "blonde",
  "brunette",
  "creampie",
  "cumshot",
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
  filter: `tag:${slug}`,
}));
