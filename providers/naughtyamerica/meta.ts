import { Info, ProviderContext } from "../types";
import { fetchHtml } from "./posts";

export const getMeta = async function ({
  link,
  providerContext,
}: {
  link: string;
  providerContext: ProviderContext;
}): Promise<Info> {
  const { axios, cheerio, commonHeaders } = providerContext;
  const headers = { ...(commonHeaders || {}), Referer: "https://www.naughtyamerica.com/" };
  const html = await fetchHtml(axios, link, headers);
  const $ = cheerio.load(html);
  const title = $('meta[property="og:title"]').attr("content") || "Naughty America Scene";
  const image = $('meta[property="og:image"]').attr("content") || "";
  const synopsis = $('meta[property="og:description"]').attr("content") || "";
  return {
    title: String(title),
    synopsis: `${String(synopsis)} [Trailer only — full scene needs Naughty America membership]`.trim(),
    image: String(image),
    poster: String(image),
    imdbId: "",
    type: "movie",
    linkList: [
      {
        title: "Watch Trailer",
        quality: "1080p",
        directLinks: [{ title: String(title), link, type: "movie" }],
      },
    ],
  };
};
