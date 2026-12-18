# POST /auth/refresh

## 概要

Refresh Tokenを更新し、新しいAccess TokenとRefresh Tokenを発行します。

Refresh Tokenは端末単位でローテーションします。

無効化済みRefresh Tokenを再利用した場合は、その端末のセッションを失効させます。

## 認証

Refresh Tokenを本文で受け取る案です。

認証ヘッダーではなく、リクエスト本文の`refreshToken`を使用します。

## リクエスト

`Content-Type: application/json`

```json
{
  "refreshToken": "refresh_token"
}
```

| 項目 | 型 | 必須 | 内容 |
|---|---|---:|---|
| `refreshToken` | string | はい | 現在の端末で使用中のRefresh Token |

## 成功レスポンス

ステータスコードは`200 OK`です。

```json
{
  "accessToken": "new_access_token",
  "refreshToken": "new_refresh_token",
  "expiresIn": 900,
  "tokenType": "Bearer"
}
```

## エラー

| ステータス | 状況 |
|---|---|
| 400 | リクエスト形式が不正 |
| 401 | Refresh Tokenが無効、期限切れ、または再利用検知 |
| 429 | レート制限超過 |

## 未決事項

- Refresh Tokenを本文、Cookie、ヘッダーのどこで受け取るか
- 同時Refresh要求時の競合処理
- Refresh Tokenの永続保存形式
- 再利用検知時に失効するセッション範囲
