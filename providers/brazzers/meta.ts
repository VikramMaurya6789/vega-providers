import { Info, ProviderContext } from "../types";

export const cleanLink = (link: string) => String(link).split("#")[0];

export const getMeta = async function ({
  link,
  providerContext,
}: {
  link: string;
  providerContext: ProviderContext;
}): Promise<Info> {
  const { axios, cheerio, commonHeaders } = providerContext;
  const headers = { ...(commonHeaders || {}), Referer: "https://www.brazzers.com/" };
  const pageUrl = cleanLink(link);
  const res = await axios.get(pageUrl, { headers, responseType: "text" });
  const html = typeof res.data === "string" ? res.data : String(res.data || "");
  const $ = cheerio.load(html);
  let title = $('meta[property="og:title"]').attr("content") || "Brazzers Scene";
  let image = $('meta[property="og:image"]').attr("content") || "";
  let synopsis = $('meta[property="og:description"]').attr("content") || "";
  $('script[type="application/ld+json"]').each((_: any, el: any) => {
    try {
      const data = JSON.parse($(el).html() || "{}");
      const items = Array.isArray(data) ? data : [data];
      for (const item of items) {
        if (item?.["@type"] === "VideoObject") {
          if (item.name) title = item.name;
          if (item.thumbnailUrl) image = Array.isArray(item.thumbnailUrl) ? item.thumbnailUrl[0] : item.thumbnailUrl;
          if (item.description) synopsis = item.description;
        }
      }
    } catch {
      // ignore malformed ld+json blocks
    }
  });
  return {
    title: String(title),
    synopsis: `${String(synopsis)} [Preview only — full scene needs Brazzers membership]`.trim(),
    image: String(image),
    poster: String(image),
    imdbId: "",
    type: "movie",
    linkList: [
      {
        title: "Watch Preview",
        quality: "720p",
        directLinks: [{ title: String(title), link, type: "movie" }],
      },
    ],
  };
};
