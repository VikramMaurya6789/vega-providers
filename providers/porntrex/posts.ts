import { Post, ProviderContext } from "../types";

const BASE = "https://www.porntrex.com";

export const parseList = (html: string, cheerio: any): Post[] => {
  const $ = cheerio.load(html);
  const posts: Post[] = [];
  const seen = new Set<string>();
  $("div.video-item").each((_: any, el: any) => {
    const anchor = $(el).find("a.thumb").first();
    const href = anchor.attr("href") || "";
    if (!href || seen.has(href)) return;
    const title = (
      $(el).find("p.inf a").first().attr("title") ||
      $(el).find("img.cover").first().attr("alt") ||
      ""
    ).trim();
    if (!title) return;
    let image = $(el).find("img.cover").first().attr("data-src") || "";
    if (image.startsWith("//")) image = `https:${image}`;
    const duration = $(el).find("div.durations").first().text().trim();
    const quality = $(el).find("span.quality").first().text().trim();
    seen.add(href);
    posts.push({
      title,
      link: href.startsWith("http") ? href : `${BASE}${href}`,
      image,
      cornerTag: duration || undefined,
      tag: quality || undefined,
    });
  });
  return posts;
};

export const fetchList = async (
  url: string,
  providerContext: ProviderContext,
  signal?: AbortSignal
): Promise<Post[]> => {
  const { axios, cheerio, commonHeaders } = providerContext;
  const headers = { ...(commonHeaders || {}), Referer: `${BASE}/` };
  const res = await axios.get(url, { signal, headers, responseType: "text" });
  const html = typeof res.data === "string" ? res.data : String(res.data || "");
  return parseList(html, cheerio);
};

export const getPosts = async function ({
  filter,
  page,
  signal,
  providerContext,
}: {
  filter: string;
  page: number;
  providerValue: string;
  signal: AbortSignal;
  providerContext: ProviderContext;
}): Promise<Post[]> {
  const p = page || 1;
  let url: string;
  if (!filter || filter === "latest") {
    url = p > 1 ? `${BASE}/latest-updates/${p}/` : `${BASE}/latest-updates/`;
  } else if (filter === "home") {
    url = `${BASE}/`;
  } else if (filter.startsWith("category:")) {
    // Category pages are single-page (JS load-more on the site itself)
    url = `${BASE}/categories/${filter.slice("category:".length)}/`;
  } else {
    url = `${BASE}/${filter}`;
  }
  return fetchList(url, providerContext, signal);
};

export const getSearchPosts = async function ({
  searchQuery,
  page,
  signal,
  providerContext,
}: {
  searchQuery: string;
  page: number;
  providerValue: string;
  signal: AbortSignal;
  providerContext: ProviderContext;
}): Promise<Post[]> {
  if (!searchQuery?.trim()) return [];
  const q = searchQuery.trim().replace(/\s+/g, "-");
  const p = page || 1;
  return fetchList(
    p > 1 ? `${BASE}/search/${q}/${p}/` : `${BASE}/search/${q}/`,
    providerContext,
    signal
  );
};
