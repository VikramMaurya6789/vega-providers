import { Post, ProviderContext } from "../types";

const BASE = "https://www.naughtyamerica.com";

export const fetchHtml = async (
  axios: any,
  url: string,
  headers: any,
  signal?: AbortSignal
): Promise<string> => {
  let lastErr: any = null;
  for (let i = 0; i < 3; i++) {
    try {
      const res = await axios.get(url, { signal, headers, responseType: "text" });
      return typeof res.data === "string" ? res.data : String(res.data || "");
    } catch (e) {
      lastErr = e;
    }
  }
  throw lastErr || new Error(`NaughtyAmerica: failed to fetch ${url}`);
};

export const getPosts = async function ({
  filter,
  signal,
  providerContext,
}: {
  filter: string;
  page: number;
  providerValue: string;
  signal: AbortSignal;
  providerContext: ProviderContext;
}): Promise<Post[]> {
  const { axios, cheerio, commonHeaders } = providerContext;
  const headers = { ...(commonHeaders || {}), Referer: `${BASE}/` };
  const path = filter && filter !== "home" ? filter : "porn";
  const html = await fetchHtml(axios, `${BASE}/${path}`, headers, signal);
  const $ = cheerio.load(html);
  const posts: Post[] = [];
  const seen = new Set<string>();
  $('a[href*="/scene/"]').each((_: any, el: any) => {
    const href = $(el).attr("href") || "";
    if (!/\/scene\/[a-z0-9-]+-\d+\/?$/.test(href) || seen.has(href)) return;
    const container = $(el).closest("div, li, article");
    const img = container.find("img").first();
    const title = (
      $(el).attr("title") ||
      img.attr("alt") ||
      $(el).text() ||
      ""
    )
      .replace(/\s+/g, " ")
      .trim();
    if (!title) return;
    const image = img.attr("src") || img.attr("data-src") || img.attr("data-lazy-src") || "";
    const preview =
      container.find("[data-desktop-video]").first().attr("data-desktop-video") || undefined;
    seen.add(href);
    posts.push({
      title,
      link: href.startsWith("http") ? href : `${BASE}${href}`,
      image,
      preview,
      tag: "Trailer",
    });
  });
  return posts;
};

export const getSearchPosts = async function (): Promise<Post[]> {
  // No public search listing verified; return nothing rather than fail.
  return [];
};
