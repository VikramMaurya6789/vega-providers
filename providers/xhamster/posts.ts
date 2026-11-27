import { Post, ProviderContext } from "../types";

const BASE = "https://xhamster.com";

export const parseInitials = (html: string): any | null => {
  const m = html.match(
    /<script id=["']initials-script["'][^>]*>([\s\S]*?)<\/script>/i
  );
  if (!m) return null;
  let raw = m[1].trim();
  raw = raw.replace(/^window\.initials\s*=\s*/, "").replace(/;\s*$/, "");
  try {
    return JSON.parse(raw);
  } catch {
    return null;
  }
};

export const collectThumbs = (node: any, out: any[] = []): any[] => {
  if (!node || typeof node !== "object") return out;
  if (Array.isArray(node)) {
    for (const item of node) collectThumbs(item, out);
    return out;
  }
  for (const [key, value] of Object.entries(node)) {
    if (key === "videoThumbProps" && Array.isArray(value)) {
      out.push(...value);
    } else {
      collectThumbs(value, out);
    }
  }
  return out;
};

const formatDuration = (sec: any): string | undefined => {
  const s = Number(sec);
  if (!s || Number.isNaN(s)) return undefined;
  const h = Math.floor(s / 3600);
  const m = Math.floor((s % 3600) / 60);
  const r = Math.floor(s % 60);
  const mm = h > 0 ? String(m).padStart(2, "0") : String(m);
  const ss = String(r).padStart(2, "0");
  return h > 0 ? `${h}:${mm}:${ss}` : `${mm}:${ss}`;
};

const fetchList = async (
  url: string,
  providerContext: ProviderContext,
  signal?: AbortSignal
): Promise<Post[]> => {
  const { axios, commonHeaders } = providerContext;
  const headers = { ...(commonHeaders || {}), Referer: `${BASE}/` };
  let res = await axios.get(url, { signal, headers, responseType: "text" });
  let html = typeof res.data === "string" ? res.data : String(res.data || "");
  if (html.length < 50000) {
    // transient thin page — one retry
    res = await axios.get(url, { signal, headers, responseType: "text" });
    html = typeof res.data === "string" ? res.data : String(res.data || "");
  }
  const data = parseInitials(html);
  if (!data) return [];
  const items = collectThumbs(data);
  const seen = new Set<string>();
  const posts: Post[] = [];
  for (const item of items) {
    const link = item?.pageURL
      ? item.pageURL.startsWith("http")
        ? item.pageURL
        : `${BASE}${item.pageURL}`
      : "";
    if (!link || !item?.title || seen.has(link)) continue;
    seen.add(link);
    posts.push({
      title: String(item.title),
      link,
      image: item.thumbURL || item.imageURL || "",
      cornerTag: formatDuration(item.duration),
      tag: item.isUHD ? "4K UHD" : undefined,
    });
  }
  return posts;
};

const pageSuffix = (page: number) => (page > 1 ? `?page=${page}` : "");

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
    url = page > 1 ? `${BASE}/?page=${page}` : `${BASE}/`;
  } else if (filter.startsWith("category:")) {
    url = `${BASE}/categories/${filter.slice("category:".length)}${pageSuffix(page)}`;
  } else if (filter.startsWith("search:")) {
    url = `${BASE}/search/${filter.slice("search:".length)}${pageSuffix(page)}`;
  } else {
    url = `${BASE}/${filter}${pageSuffix(page)}`;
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
  const q = searchQuery.trim().replace(/\s+/g, "+");
  return fetchList(
    `${BASE}/search/${q}${pageSuffix(page)}`,
    providerContext,
    signal
  );
};
