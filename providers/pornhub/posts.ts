import { Post, ProviderContext } from "../types";

const BASE = "https://www.pornhub.com";

const parseList = (html: string, cheerio: any): Post[] => {
  const $ = cheerio.load(html);
  const posts: Post[] = [];
  const seen = new Set<string>();
  $("li[data-video-vkey]").each((_: any, el: any) => {
    const vkey = $(el).attr("data-video-vkey");
    if (!vkey || seen.has(vkey)) return;
    const anchor = $(el).find("a").first();
    const img = $(el).find("img.js-videoThumb, img.videoThumb").first();
    const title = (img.attr("alt") || anchor.attr("title") || "").trim();
    const image = anchor.attr("data-poster") || img.attr("src") || "";
    const duration = $(el).find("span.bgEffect.time").first().text().trim();
    if (!title) return;
    seen.add(vkey);
    posts.push({
      title,
      link: `${BASE}/view_video.php?viewkey=${vkey}`,
      image,
      cornerTag: duration || undefined,
    });
  });
  return posts;
};

const fetchList = async (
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
  } else if (filter === "categories") {
    // category index itself has no video list; fall back to the main feed
    url = `${BASE}/video${pageSuffix(page, false)}`;
  } else if (filter.startsWith("search:")) {
    const q = encodeURIComponent(filter.slice("search:".length));
    url = `${BASE}/video/search?search=${q}${pageSuffix(page, true)}`;
  } else if (filter.startsWith("c:")) {
    url = `${BASE}/video?c=${filter.slice(2)}${pageSuffix(page, true)}`;
  } else {
    url = `${BASE}/${filter}${pageSuffix(page, filter.includes("?"))}`;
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
    `${BASE}/video/search?search=${q}${pageSuffix(page, true)}`,
    providerContext,
    signal
  );
};
