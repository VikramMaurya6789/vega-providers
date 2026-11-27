import { Post, ProviderContext } from "../types";

const BASE = "https://www.brazzers.com";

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
  const { axios, cheerio, commonHeaders } = providerContext;
  const headers = { ...(commonHeaders || {}), Referer: `${BASE}/` };
  const p = page || 1;
  const url = p > 1 ? `${BASE}/videos?page=${p}` : `${BASE}/videos`;
  const res = await axios.get(url, { signal, headers, responseType: "text" });
  const html = typeof res.data === "string" ? res.data : String(res.data || "");
  const $ = cheerio.load(html);
  const posts: Post[] = [];
  const seen = new Set<string>();
  $("div.card").each((_: any, el: any) => {
    const anchor = $(el).find("a.js-card-link").first();
    const href = anchor.attr("href") || "";
    if (!href || seen.has(href)) return;
    const title = (anchor.attr("title") || $(el).find("img").first().attr("alt") || "").trim();
    if (!title) return;
    const source = $(el).find("picture source").first().attr("srcset") || "";
    const image =
      source.split(",")[0].trim().split(" ")[0] ||
      $(el).find("img").first().attr("src") ||
      "";
    const mediabook = $(el).find("[data-mediabook-src]").first().attr("data-mediabook-src") || "";
    seen.add(href);
    // The card's own preview-clip base travels inside the link fragment so
    // getStream can return THIS scene's preview, not a related video's.
    const mbBase = mediabook.replace(/mediabook_\d+p\.mp4.*$/, "");
    posts.push({
      title,
      link: `${BASE}${href}${mbBase ? `#mb=${mbBase}` : ""}`,
      image,
      preview: mediabook || undefined,
      tag: "Preview",
    });
  });
  return posts;
};

export const getSearchPosts = async function (): Promise<Post[]> {
  // Brazzers exposes no public search listing; return nothing rather than fail.
  return [];
};
