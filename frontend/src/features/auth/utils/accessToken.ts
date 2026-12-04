/* accessToken - Access Token 메모리 저장소 (#70)
 - XSS로 읽히지 않도록 sessionStorage/localStorage에 저장하지 않고 모듈 변수에만 둔다.
 - 새로고침하면 사라지며, 다음 API 호출이 401을 받으면 http 인터셉터가
   Refresh Token 쿠키(HttpOnly)로 다시 발급받는다.
 */

let token: string | null = null;

export const accessToken = {
  get: () => token,
  set: (value: string) => {
    token = value;
  },
  clear: () => {
    token = null;
  },
};
