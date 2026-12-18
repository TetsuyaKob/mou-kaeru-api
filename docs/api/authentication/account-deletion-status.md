# GET /account/deletion-status

## 概要

短期確認トークンを使用して、アカウント削除の状態を取得します。

通常のAccess Tokenは使用しません。

## 認証

短期確認トークンをBearer形式で使用します。

```text
Authorization: Bearer <deletion_confirmation_token>
```

## リクエスト

本文はありません。

## 成功レスポンス

ステータスコードは`200 OK`です。

```json
{
  "status": "IN_PROGRESS",
  "requestedAt": "2026-12-18T12:00:00Z",
  "completedAt": null
}
```

| 項目 | 型 | 内容 |
|---|---|---|
| `status` | string | `ACCEPTED`、`IN_PROGRESS`、`COMPLETED`、`FAILED` |
| `requestedAt` | date-time | 削除要求の受付時刻 |
| `completedAt` | date-time または null | 削除完了時刻 |

## エラー

| ステータス | 状況 |
|---|---|
| 401 | 確認トークンがない、無効、または失効 |
| 404 | 削除要求が存在しない、または参照できない |
| 410 | 確認期間または削除処理の参照期間が終了 |
| 429 | レート制限超過 |

## 未決事項

- 確認トークンのクライアントへの渡し方
- 確認トークンをクエリパラメータで渡すか、ヘッダーで渡すか
- 確認トークン期限切れ時のステータス
- 削除完了後の状態保持期間
- `FAILED`時に利用者へ公開可能な失敗理由
