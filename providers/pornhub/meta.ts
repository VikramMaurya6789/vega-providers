import { Info, ProviderContext } from "../types";

export const extractFlashvars = (html: string): any | null => {
  const m = html.match(/var\s+flashvars_\d+\s*=\s*(\{[\s\S]+?\});\s*\n/);
  if (!m) return null;
  try {
    return JSON.parse(m[1]);
  } catch {
    return null;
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
  const headers = { ...(commonHeaders || {}), Referer: "https://www.pornhub.com/" };
  const res = await axios.get(link, { headers, responseType: "text" });
  const html = typeof res.data === "string" ? res.data : String(res.data || "");
  const $ = cheerio.load(html);
  const flashvars = extractFlashvars(html);
  const title =
    flashvars?.video_title ||
    $('meta[property="og:title"]').attr("content") ||
    "PornHub Video";
  const image =
    $('meta[property="og:image"]').attr("content") ||
    flashvars?.image_url ||
    "";
  const tags: string[] = [];
  $("a.item, .categoriesWrapper a, .tagsWrapper a").each((_: any, el: any) => {
    const t = $(el).text().trim();
    if (t && !tags.includes(t)) tags.push(t);
  });
  return {
    title: String(title),
    synopsis: tags.length ? `Tags: ${tags.slice(0, 20).join(", ")}` : "",
    image: String(image),
    poster: String(image),
    imdbId: "",
    type: "movie",
    tags: tags.slice(0, 20),
    linkList: [
      {
        title: "Watch",
        quality: "1080p",
        directLinks: [{ title: String(title), link, type: "movie" }],
      },
    ],
  };
};
