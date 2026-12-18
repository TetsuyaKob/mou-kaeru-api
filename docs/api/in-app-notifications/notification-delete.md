# DELETE /notifications/{notificationId}

## 概要

認証中の利用者の通知を一件削除します。

## 認証

Bearer形式のAccess Tokenを使用します。

## リクエスト

パスパラメータ`notificationId`で通知を特定します。

## 成功レスポンス

ステータスコードは`204 No Content`です。

レスポンス本文はありません。

## エラー

| ステータス | 状況 |
|---|---|
| 401 | Access Tokenがない、無効、または失効 |
| 404 | 通知が存在しない、または利用者の通知ではない |
| 429 | レート制限超過 |
