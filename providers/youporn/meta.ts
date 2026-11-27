import { Info, ProviderContext } from "../types";

export const extractDefs = (html: string): any[] | null => {
  const m = html.match(/"mediaDefinitions"\s*:\s*(\[[\s\S]*?\])\s*[,}]/);
  if (!m) return null;
  try {
    return JSON.parse(m[1].replace(/\\\//g, "/"));
  } catch {
    return null;
  }
};

const playervar = (html: string, key: string): string => {
  const marker = '"' + key + '"';
  const ki = html.indexOf(marker);
  if (ki < 0) return "";
  const colon = html.indexOf(":", ki + marker.length);
  if (colon < 0) return "";
  const start = html.indexOf('"', colon);
  if (start < 0) return "";
  let i = start + 1;
  while (i < html.length) {
    if (html.charCodeAt(i) === 92) { i += 2; continue; }
    if (html[i] === '"') break;
    i++;
  }
  const raw = html.slice(start, i + 1);
  try {
    return JSON.parse(raw);
  } catch {
    return raw.slice(1, -1).replace(/\//g, "/");
  }
};

export const getMeta = async function ({
  link,
  providerContext,
}: {
  link: string;
  providerContext: ProviderContext;
}): Promise<Info> {
  const { axios, cheerio, commonHeaders } = providerContext;
  const headers = { ...(commonHeaders || {}), Referer: "https://www.youporn.com/" };
  const res = await axios.get(link, { headers, responseType: "text" });
  const html = typeof res.data === "string" ? res.data : String(res.data || "");
  const $ = cheerio.load(html);
  const title =
    playervar(html, "video_title") ||
    $('meta[property="og:title"]').attr("content") ||
    "YouPorn Video";
  const image =
    playervar(html, "image_url") ||
    $('meta[property="og:image"]').attr("content") ||
    "";
  return {
    title: String(title),
    synopsis: "",
    image: String(image),
    poster: String(image),
    imdbId: "",
    type: "movie",
    linkList: [
      {
        title: "Watch",
        quality: "1080p",
        directLinks: [{ title: String(title), link, type: "movie" }],
      },
    ],
  };
};
