# POST /auth/logout-all

## 概要

利用者の全端末のRefresh Tokenとセッションを失効させます。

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
