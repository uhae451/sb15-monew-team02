import type { UserId } from "@/types/ids";

export type User = {
  id: UserId;
  email: string;
  nickname: string;
  createdAt: string;
  /* 프로필 이미지 주소 (#86). 없으면 null, 기능 추가 전에 저장된 세션이면 undefined */
  profileImageUrl?: string | null;
};

/* 로그인·토큰 재발급 응답: User + Access Token (Refresh Token은 HttpOnly 쿠키로 전달) */
export type AuthResponse = User & { accessToken: string };

/* 응답은 모두 User로 동일 */
export type SignUpBody = { email: string; nickname: string; password: string };
export type LoginBody = { email: string; password: string };
export type UpdateUserBody = { nickname: string };
