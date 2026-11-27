import { Catalog } from "../types";

export const catalog: Catalog[] = [
  { title: "Home", filter: "home" },
  { title: "Latest Videos", filter: "video" },
  { title: "Categories", filter: "categories" },
];

// Genre browsing runs through PornHub search (stable, no fragile category ids)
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
  "Solo Female",
  "Squirt",
  "Teen",
  "Threesome",
].map((name) => ({ title: name, filter: `search:${name}` }));
