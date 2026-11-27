import { Post, ProviderContext } from "../types";

const API = "https://api.redtube.com/";

const fetchVideos = async (
  params: Record<string, string>,
  page: number,
  providerContext: ProviderContext,
  signal?: AbortSignal
): Promise<Post[]> => {
  const { axios } = providerContext;
  const query = new URLSearchParams({
    data: "redtube.Videos.searchVideos",
    output: "json",
    thumbsize: "big",
    page: String(page || 1),
    ...params,
  }).toString();
  const res = await axios.get(`${API}?${query}`, { signal });
  const videos = res.data?.videos || [];
  return videos
    .map((entry: any) => entry?.video)
    .filter((v: any) => v && v.video_id && v.title)
    .map((v: any) => ({
      title: String(v.title),
      link: `https://www.redtube.com/${v.video_id}`,
      image: v.default_thumb || v.thumb || "",
      cornerTag: v.duration || undefined,
    }));
};

const parseFilter = (filter: string): Record<string, string> => {
  const params: Record<string, string> = {};
  if (!filter) return { search: "latest" };
  for (const pair of filter.split("&")) {
    const idx = pair.indexOf("=");
    if (idx > 0) {
      params[decodeURIComponent(pair.slice(0, idx))] =
        decodeURIComponent(pair.slice(idx + 1));
    }
  }
  return params;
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
  return fetchVideos(parseFilter(filter), page, providerContext, signal);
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
  return fetchVideos(
    { search: searchQuery.trim() },
    page,
    providerContext,
    signal
  );
};
