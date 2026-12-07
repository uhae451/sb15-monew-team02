import { useEffect, useState } from "react";
import { useNavigate, useSearchParams } from "react-router";
import { getArticle } from "@/api/articles";
import type { LoungeArticle } from "@/api/lounges/types";
import type { ArticleId } from "@/types/ids";
import PostWriteForm from "@/features/lounges/components/PostWriteForm";
import { useAuthInfo } from "@/features/auth/hooks/useAuthInfo";
import { normalizeError } from "@/shared/lib/normalizeError";

// 기사 제목·요약의 HTML 태그를 걷어낸 글자만
const toPlainText = (html: string) => new DOMParser().parseFromString(html, "text/html").body.textContent ?? "";

/* 라운지 글쓰기 페이지
 * ?loungeId=  라운지에서 들어옴: 그 라운지의 최근 기사에서 고르고, 그 라운지를 기본 선택
 * ?articleId= 기사 팝업에서 들어옴: 그 기사로 고정 */
export default function LoungeWritePage() {
  const [params] = useSearchParams();
  const loungeId = params.get("loungeId") ?? undefined;
  const articleId = params.get("articleId");
  const { userId } = useAuthInfo();
  const navigate = useNavigate();
  const [article, setArticle] = useState<LoungeArticle | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!articleId || !userId) return;
    let active = true;
    getArticle(articleId as ArticleId, userId)
      .then((item) => {
        if (!active) return;
        setArticle({
          id: item.id,
          source: item.source,
          sourceUrl: item.sourceUrl,
          title: toPlainText(item.title),
          publishDate: item.publishDate,
          summary: toPlainText(item.summary),
        });
      })
      .catch((e) => {
        if (active) setError(normalizeError(e).message);
      });
    return () => {
      active = false;
    };
  }, [articleId, userId]);

  const goBack = () => {
    if (window.history.length > 1) navigate(-1);
    else navigate(loungeId ? `/lounges/${loungeId}` : "/lounges");
  };

  const body = (() => {
    if (!loungeId && !articleId) {
      return <p className="text-14-r text-gray-500">글을 쓸 라운지나 기사를 먼저 골라 주세요.</p>;
    }
    if (articleId && error) return <p role="alert" className="text-14-r text-gray-500">{error}</p>;
    if (articleId && !article) return <p role="status" className="text-14-r text-gray-500">기사를 불러오는 중입니다.</p>;
    return (
      <PostWriteForm
        loungeId={loungeId}
        fixedArticle={article ?? undefined}
        onCancel={goBack}
        onCreated={(post) => navigate(`/lounges/posts/${post.id}`, { replace: true })}
      />
    );
  })();

  return <div className="mx-auto flex w-full max-w-[800px] flex-col gap-4 pb-16">{body}</div>;
}
