import { Catalog } from "../types";

export const catalog: Catalog[] = [
  { title: "Latest", filter: "latest" },
  { title: "4K / UHD Videos", filter: "category:4k-porn" },
  { title: "Home", filter: "home" },
];

export const genres: Catalog[] = [
  "anal",
  "asian",
  "big-tits",
  "blonde",
  "brunette",
  "creampie",
  "ebony",
  "hardcore",
  "indian",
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
  title: slug
    .split("-")
    .map((w) => w.charAt(0).toUpperCase() + w.slice(1))
    .join(" "),
  filter: `category:${slug}`,
}));
