# GET /notifications/unread-count

## 概要

認証中の利用者の未読通知件数を取得します。

## 認証

Bearer形式のAccess Tokenを使用します。

## リクエスト

本文はありません。

## 成功レスポンス

ステータスコードは`200 OK`です。

```json
{
  "unreadCount": 3
}
```

## エラー

| ステータス | 状況 |
|---|---|
| 401 | Access Tokenがない、無効、または失効 |
| 429 | レート制限超過 |
