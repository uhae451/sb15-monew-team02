import { http } from "@/shared/lib/http";
import type * as T from "@/api/lounges/types";
import type { ArticleId } from "@/types/ids";

export async function getLoungeHome(signal?: AbortSignal): Promise<T.LoungeHome> {
  const { data } = await http.get<T.LoungeHome>("/lounges/home", { signal });
  return data;
}

/* 전체 라운지 목록: 글 많은 순(POSTS) · 가나다순(NAME), keyword가 있으면 이름 검색. nextCursor는 다음 page 번호 */
export async function getLounges(
  params: { keyword?: string; sort?: T.LoungeSort; page?: number; size?: number },
  signal?: AbortSignal,
): Promise<T.LoungeSummaryPage> {
  const { data } = await http.get<T.LoungeSummaryPage>("/lounges", {
    params: {
      keyword: params.keyword || undefined,
      sort: params.sort ?? "POSTS",
      page: params.page ?? 0,
      size: params.size ?? 30,
    },
    signal,
  });
  return data;
}

export async function getLounge(loungeId: string, signal?: AbortSignal): Promise<T.LoungeDetail> {
  const { data } = await http.get<T.LoungeDetail>(`/lounges/${loungeId}`, { signal });
  return data;
}

export async function getLoungeArticles(loungeId: string, signal?: AbortSignal): Promise<T.LoungeArticle[]> {
  const { data } = await http.get<T.LoungeArticle[]>(`/lounges/${loungeId}/articles`, { signal });
  return data;
}

export async function getLoungesOfArticle(articleId: ArticleId, signal?: AbortSignal): Promise<T.LoungeTag[]> {
  const { data } = await http.get<T.LoungeTag[]>(`/lounges/by-article/${articleId}`, { signal });
  return data;
}

export async function getLatestPosts(
  loungeId: string,
  params: { cursor?: string | null; after?: string | null; limit?: number },
  signal?: AbortSignal,
): Promise<T.LoungePostPage> {
  const query = {
    limit: params.limit ?? 10,
    ...(params.cursor ? { cursor: params.cursor } : {}),
    ...(params.after ? { after: params.after } : {}),
  };
  const { data } = await http.get<T.LoungePostPage>(`/lounges/${loungeId}/posts`, { params: query, signal });
  return data;
}

/* 투표 글: 진행 중인 투표가 위, 마감된 투표가 아래 (각각 최신 글 순). nextCursor는 다음 page 번호 */
export async function getPollPosts(
  loungeId: string,
  params: { page?: number; limit?: number },
  signal?: AbortSignal,
): Promise<T.LoungePostPage> {
  const { data } = await http.get<T.LoungePostPage>(`/lounges/${loungeId}/polls`, {
    params: { page: params.page ?? 0, limit: params.limit ?? 10 },
    signal,
  });
  return data;
}

export async function getHotPosts(loungeId: string, signal?: AbortSignal): Promise<T.LoungePost[]> {
  const { data } = await http.get<T.LoungePost[]>(`/lounges/${loungeId}/hot-posts`, { signal });
  return data;
}

export async function getPopularPosts(period: T.PopularPeriod, signal?: AbortSignal): Promise<T.LoungePost[]> {
  const { data } = await http.get<T.LoungePost[]>("/lounge-posts/popular", { params: { period }, signal });
  return data;
}

export async function getPost(postId: string, signal?: AbortSignal): Promise<T.LoungePost> {
  const { data } = await http.get<T.LoungePost>(`/lounge-posts/${postId}`, { signal });
  return data;
}

export async function createPost(body: T.CreatePostBody): Promise<T.LoungePost> {
  const { data } = await http.post<T.LoungePost>("/lounge-posts", body);
  return data;
}

/* 글 수정: 작성자만, 제목·내용만 */
export async function updatePost(postId: string, body: { title: string; content: string }): Promise<T.LoungePost> {
  const { data } = await http.patch<T.LoungePost>(`/lounge-posts/${postId}`, body);
  return data;
}

export async function deletePost(postId: string): Promise<void> {
  await http.delete<void>(`/lounge-posts/${postId}`);
}

export async function likePost(postId: string): Promise<T.PostLike> {
  const { data } = await http.post<T.PostLike>(`/lounge-posts/${postId}/likes`);
  return data;
}

export async function unlikePost(postId: string): Promise<T.PostLike> {
  const { data } = await http.delete<T.PostLike>(`/lounge-posts/${postId}/likes`);
  return data;
}

export async function getPostComments(postId: string, signal?: AbortSignal): Promise<T.PostComment[]> {
  const { data } = await http.get<T.PostComment[]>(`/lounge-posts/${postId}/comments`, { signal });
  return data;
}

export async function createPostComment(
  postId: string,
  body: { content: string; parentId?: string | null },
): Promise<T.PostComment> {
  const { data } = await http.post<T.PostComment>(`/lounge-posts/${postId}/comments`, body);
  return data;
}

/* 댓글·답글 수정: 작성자만, 내용만 */
export async function updatePostComment(commentId: string, body: { content: string }): Promise<T.PostComment> {
  const { data } = await http.patch<T.PostComment>(`/lounge-posts/comments/${commentId}`, body);
  return data;
}

export async function deletePostComment(commentId: string): Promise<void> {
  await http.delete<void>(`/lounge-posts/comments/${commentId}`);
}

export async function votePoll(postId: string, optionId: string): Promise<T.Poll> {
  const { data } = await http.post<T.Poll>(`/lounge-posts/${postId}/poll/votes`, { optionId });
  return data;
}
