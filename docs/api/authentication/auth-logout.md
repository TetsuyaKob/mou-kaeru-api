# POST /auth/logout

## 概要

現在の端末のRefresh Tokenとセッションを失効させます。

ログアウト済み端末の必要最小限の情報は90日保持します。

## 認証

Bearer形式のAccess Tokenを使用します。

```text
Authorization: Bearer <access_token>
```

## リクエスト

本文はありません。

## 成功レスポンス

ステータスコードは`204 No Content`です。

レスポンス本文はありません。

## エラー

| ステータス | 状況 |
|---|---|
| 401 | Access Tokenがない、無効、または失効 |
| 429 | レート制限超過 |
