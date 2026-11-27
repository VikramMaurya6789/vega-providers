import { Post, ProviderContext } from "../types";

const BASE = "https://www.xvideos.com";

const parseList = (html: string, cheerio: any): Post[] => {
  const $ = cheerio.load(html);
  const posts: Post[] = [];
  const seen = new Set<string>();
  $("div.thumb-block").each((_: any, el: any) => {
    const titleAnchor = $(el).find("p.title a").first();
    const href = titleAnchor.attr("href") || "";
    const title = (titleAnchor.attr("title") || titleAnchor.text() || "")
      .replace(/\s+/g, " ")
      .trim();
    const img = $(el).find("img").first();
    const image = img.attr("data-src") || "";
    const duration = $(el).find("span.duration").first().text().trim();
    const hd = $(el).find("span.video-hd-mark").first().text().trim();
    if (!href || !title || seen.has(href)) return;
    seen.add(href);
    posts.push({
      title,
      link: href.startsWith("http") ? href : `${BASE}${href}`,
      image,
      cornerTag: duration || undefined,
      tag: hd || undefined,
      preview: img.attr("data-pvv") || undefined,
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
    url = p > 1 ? `${BASE}/new/${p}` : `${BASE}/`;
  } else if (filter === "new") {
    url = `${BASE}/new/${p}`;
  } else if (filter === "best") {
    url = `${BASE}/best/`;
  } else if (filter.startsWith("c:")) {
    url = p > 1 ? `${BASE}/c/${filter.slice(2)}/${p}` : `${BASE}/c/${filter.slice(2)}`;
  } else if (filter.startsWith("tag:")) {
    url =
      p > 1
        ? `${BASE}/tags/${filter.slice(4)}/${p}`
        : `${BASE}/tags/${filter.slice(4)}`;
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
  return fetchList(
    `${BASE}/?k=${q}&p=${page || 1}`,
    providerContext,
    signal
  );
};
