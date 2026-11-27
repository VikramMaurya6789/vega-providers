import { Info, ProviderContext } from "../types";

export const setter = (html: string, name: string): string => {
  const marker = `${name}('`;
  const idx = html.indexOf(marker);
  if (idx < 0) return "";
  const start = idx + marker.length;
  const end = html.indexOf("'", start);
  return end > start ? html.slice(start, end) : "";
};

export const getMeta = async function ({
  link,
  providerContext,
}: {
  link: string;
  providerContext: ProviderContext;
}): Promise<Info> {
  const { axios, cheerio, commonHeaders } = providerContext;
  const headers = { ...(commonHeaders || {}), Referer: "https://www.xvideos.com/" };
  const res = await axios.get(link, { headers, responseType: "text" });
  const html = typeof res.data === "string" ? res.data : String(res.data || "");
  const $ = cheerio.load(html);
  const title =
    setter(html, "setVideoTitle") ||
    $('meta[property="og:title"]').attr("content") ||
    "XVideos Video";
  const image =
    setter(html, "setThumbUrl") ||
    $('meta[property="og:image"]').attr("content") ||
    "";
  const tags: string[] = [];
  $('a[href^="/tags/"]').each((_: any, el: any) => {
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
