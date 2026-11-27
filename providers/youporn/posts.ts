import { Post, ProviderContext } from "../types";

const BASE = "https://www.youporn.com";

export const parseList = (html: string, cheerio: any): Post[] => {
  const $ = cheerio.load(html);
  const posts: Post[] = [];
  const seen = new Set<string>();
  $("article.video-box").each((_: any, el: any) => {
    const anchor = $(el)
      .find('a[href^="/watch/"]')
      .filter((__: any, a: any) => $(a).find("img").length > 0)
      .first();
    const href = anchor.attr("href") || $(el).find('a[href^="/watch/"]').first().attr("href") || "";
    if (!href || seen.has(href)) return;
    const img = $(el).find("img").first();
    const title =
      $(el).find("a.video-title-text span").first().text().trim() ||
      $(el).attr("aria-label") ||
      img.attr("alt") ||
      "";
    const image = img.attr("data-src") || img.attr("data-poster") || img.attr("src") || "";
    const duration = $(el).find(".tm_video_duration span").first().text().trim();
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

const pageSuffix = (page: number, hasQuery: boolean) =>
  page > 1 ? `${hasQuery ? "&" : "?"}page=${page}` : "";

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
  let url: string;
  if (!filter || filter === "home") {
    url = `${BASE}/${pageSuffix(page, false)}`;
  } else if (filter.startsWith("category:")) {
    url = `${BASE}/category/${filter.slice("category:".length)}/${pageSuffix(page, false)}`;
  } else {
    url = `${BASE}/${filter}/${pageSuffix(page, false)}`;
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
  return fetchList(
    `${BASE}/search/?query=${q}${pageSuffix(page, true)}`,
    providerContext,
    signal
  );
};
