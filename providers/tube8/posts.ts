import { Post, ProviderContext } from "../types";

const BASE = "https://www.tube8.com";

export const parseList = (html: string, cheerio: any): Post[] => {
  const $ = cheerio.load(html);
  const posts: Post[] = [];
  const seen = new Set<string>();
  $("article.video-box").each((_: any, el: any) => {
    const href = $(el).find('a[href^="/porn-video/"]').first().attr("href") || "";
    if (!href || seen.has(href)) return;
    const img = $(el).find("img").first();
    const title =
      $(el).attr("aria-label") ||
      $(el).find("a.video-title-text span").first().text().trim() ||
      img.attr("alt") ||
      "";
    const image = img.attr("data-src") || img.attr("src") || "";
    const duration = ($(el).find(".tm_video_duration").first().text() || "")
      .replace(/\s+/g, " ")
      .trim();
    if (!title) return;
    seen.add(href);
    posts.push({
      title,
      link: href.startsWith("http") ? href : `${BASE}${href}`,
      image,
      cornerTag: duration || undefined,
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
  if (!filter || filter === "home") {
    url = p > 1 ? `${BASE}/?page=${p}` : `${BASE}/`;
  } else if (filter === "newest") {
    url = p > 1 ? `${BASE}/newest/page/${p}/` : `${BASE}/newest.html/`;
  } else if (filter.startsWith("category:")) {
    url =
      p > 1
        ? `${BASE}/cat/${filter.slice("category:".length)}/?page=${p}`
        : `${BASE}/cat/${filter.slice("category:".length)}/`;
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
  const q = encodeURIComponent(searchQuery.trim());
  const p = page || 1;
  return fetchList(
    p > 1
      ? `${BASE}/searches.html/?q=${q}&page=${p}`
      : `${BASE}/searches.html/?q=${q}`,
    providerContext,
    signal
  );
};
