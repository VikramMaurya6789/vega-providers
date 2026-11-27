import { Catalog } from "../types";

export const catalog: Catalog[] = [
  { title: "Home", filter: "home" },
  { title: "4K / UHD Videos", filter: "search:4k" },
  { title: "Newest", filter: "search:new" },
  { title: "Trending", filter: "search:trending" },
  { title: "Best Weekly", filter: "search:best/weekly" },
  { title: "Best Monthly", filter: "search:best/monthly" },
];

export const genres: Catalog[] = [
  "amateur",
  "anal",
  "asian",
  "big-tits",
  "blonde",
  "blowjob",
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
  "milf",
  "massage",
  "mature",
  "pov",
  "public",
  "redhead",
  "solo",
  "squirt",
  "teen",
  "threesome",
].map((slug) => ({
  title: slug
    .split("-")
    .map((w) => w.charAt(0).toUpperCase() + w.slice(1))
    .join(" "),
  filter: `category:${slug}`,
}));
