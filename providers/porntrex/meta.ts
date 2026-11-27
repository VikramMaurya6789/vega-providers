import { Info, ProviderContext } from "../types";

export const flashvar = (html: string, key: string): string => {
  const m = html.match(new RegExp(`${key}\\s*:\\s*'([^']*)'`));
  return m ? m[1] : "";
};

export const getMeta = async function ({
  link,
  providerContext,
}: {
  link: string;
  providerContext: ProviderContext;
}): Promise<Info> {
  const { axios, cheerio, commonHeaders } = providerContext;
  const headers = { ...(commonHeaders || {}), Referer: "https://www.porntrex.com/" };
  const res = await axios.get(link, { headers, responseType: "text" });
  const html = typeof res.data === "string" ? res.data : String(res.data || "");
  const $ = cheerio.load(html);
  const title =
    flashvar(html, "video_title") ||
    $('meta[property="og:title"]').attr("content") ||
    "PornTrex Video";
  const image = $('meta[property="og:image"]').attr("content") || "";
  const categories = flashvar(html, "video_categories");
  return {
    title: String(title),
    synopsis: categories ? `Categories: ${categories}` : "",
    image: String(image),
    poster: String(image),
    imdbId: "",
    type: "movie",
    linkList: [
      {
        title: "Watch",
        quality: "2160p",
        directLinks: [{ title: String(title), link, type: "movie" }],
      },
    ],
  };
};
