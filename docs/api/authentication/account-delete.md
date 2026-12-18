# DELETE /account

## 概要

アカウント削除を非同期で受け付けます。

受付時に利用者のセッションを失効させます。

削除完了までの状態確認には、短期確認トークンを使用します。

## 認証

Bearer形式のAccess Tokenを使用します。

```text
Authorization: Bearer <access_token>
```

## リクエスト

本文はありません。

## 成功レスポンス

ステータスコードは`202 Accepted`です。

```json
{
  "deletionStatus": "ACCEPTED",
  "confirmationToken": "deletion_confirmation_token"
}
```

| 項目 | 型 | 内容 |
|---|---|---|
| `deletionStatus` | string | 削除受付状態。`ACCEPTED`または`IN_PROGRESS` |
| `confirmationToken` | string | 削除状態照会に使用する短期確認トークン |

確認トークンはレスポンス本文で返す案です。

レスポンスヘッダーで返す方式は未決です。

## エラー

| ステータス | 状況 |
|---|---|
| 401 | Access Tokenがない、無効、または失効 |
| 404 | アカウントが存在しない、または参照できない |
| 409 | 現在の状態では削除を受付できない |
| 429 | レート制限超過 |

## 未決事項

- 確認トークンの有効期限
- 確認トークンの再発行可否
- 削除対象データの範囲
- 削除ジョブの失敗時再実行
- 削除受付後に確認トークンを返す場所
