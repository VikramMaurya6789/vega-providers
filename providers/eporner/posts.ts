import { Post, ProviderContext } from "../types";

const API = "https://www.eporner.com/api/v2/video/search/";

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

const fetchVideos = async (
  query: string,
  order: string,
  page: number,
  providerContext: ProviderContext,
  signal?: AbortSignal
): Promise<Post[]> => {
  const { axios } = providerContext;
  const params = new URLSearchParams({
    query,
    per_page: "30",
    page: String(page || 1),
    thumbsize: "big",
    order: order || "latest",
    gay: "0",
    lq: "1",
    format: "json",
  }).toString();
  const res = await axios.get(`${API}?${params}`, { signal });
  const videos = res.data?.videos || [];
  return videos
    .filter((v: any) => v?.id && v?.title)
    .map((v: any) => ({
      title: String(v.title),
      link: v.url?.startsWith("http")
        ? v.url
        : `https://www.eporner.com${v.url || `/video-${v.id}/`}`,
      image: v.default_thumb?.src || v.thumbs?.[0]?.src || "",
      cornerTag: formatDuration(v.length_sec),
    }));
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
  if (filter?.startsWith("query:")) {
    return fetchVideos(filter.slice("query:".length), "latest", page, providerContext, signal);
  }
  return fetchVideos("", filter || "latest", page, providerContext, signal);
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
  return fetchVideos(searchQuery.trim(), "latest", page, providerContext, signal);
};
