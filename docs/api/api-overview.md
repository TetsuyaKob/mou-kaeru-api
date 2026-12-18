# API概要

## 1. 文書の目的

本書では、帰宅連絡アプリのバックエンドAPIが提供する機能領域と共通方針を整理します。
個々のAPIの要求・応答、ステータスコード、認可条件などの詳細は、API詳細設計で定義します。

仕様が決まっていない内容は「未決」とし、確定事項と区別します。

## 2. APIの基本方針

| 項目 | 方針 |
|---|---|
| 利用クライアント | Flutterアプリ、およびLINE Webhook |
| 通信 | HTTPS |
| データ形式 | JSONを基本とする |
| アプリ利用者の認証 | LINE Login後に発行するJWT |
| Webhookの検証 | LINE署名を検証する。JWT認証は使用しない |
| エラー形式 | RFC 9457 Problem Detailsを基本とする |
| 一覧取得 | カーソルページングを基本とする |
| 通知検索 | 通知一覧に検索機能は設けない |
| レート制限 | 開発中は設けない。本番公開前に必須化する |

APIバージョニング、日時形式、最大リクエストサイズ、ページサイズの上限は未決です。

## 3. API機能領域

| 機能領域 | 主な機能 |
|---|---|
| 認証・アカウント | LINE Login、トークン更新・失効、アカウント情報取得・削除 |
| 端末管理 | 利用者の端末情報の確認・更新・削除 |
| 通知先管理 | 招待の発行・受理、通知先の管理、デフォルト宛先の設定 |
| 帰宅連絡 | 連絡の受付、送信状態の確認、受付結果の確認、手動再送 |
| アプリ内通知 | 通知一覧・詳細・未読件数の取得、既読・削除 |
| LINE Webhook | LINEイベントの受信、署名検証、重複排除 |

## 4. API候補一覧

以下は現時点のAPI候補です。パスやHTTPメソッドは設計案を含み、最終確定ではありません。

### 認証・アカウント

| メソッド | パス候補 | 概要 |
|---|---|---|
| POST | [`/auth/line`](authentication/auth-line.md) | LINE Loginの認可結果を検証し、アプリ用トークンを発行 |
| POST | [`/auth/refresh`](authentication/auth-refresh.md) | Refresh Tokenを更新 |
| POST | [`/auth/logout`](authentication/auth-logout.md) | 現在の端末セッションを終了 |
| POST | [`/auth/logout-all`](authentication/auth-logout-all.md) | 利用者の全端末セッションを終了 |
| GET | [`/account`](authentication/account-get.md) | 認証中の利用者情報を取得 |
| DELETE | [`/account`](authentication/account-delete.md) | アカウント削除を受け付ける |
| GET | [`/account/deletion-status`](authentication/account-deletion-status.md) | 非同期のアカウント削除状態を取得 |

削除状態照会に使う短期確認トークンの仕様は未決です。

### 端末管理

| メソッド | パス候補 | 概要 |
|---|---|---|
| GET | [`/devices`](devices/devices-get.md) | 利用者の端末一覧を取得 |
| PATCH | [`/devices/current`](devices/devices-current-patch.md) | 現在端末の情報を登録兼更新 |
| DELETE | [`/devices/{deviceId}`](devices/device-delete.md) | 指定端末を削除し、関連セッションを失効 |

LINE Login成功時に端末情報をサーバーへ登録します。

現在端末の識別方法は未決です。

### 通知先・招待管理

| メソッド | パス候補 | 概要 |
|---|---|---|
| GET | [`/recipients`](recipients/recipients-get.md) | 通知先一覧を取得 |
| POST | [`/recipients/invitations`](recipients/invitations-post.md) | 招待を発行 |
| GET | [`/recipients/invitations`](recipients/invitations-get.md) | 発行済み招待を取得 |
| DELETE | [`/recipients/invitations/{invitationId}`](recipients/invitation-delete.md) | 招待を取り消す |
| GET | [`/invitations/{token}`](recipients/invitation-get.md) | 招待情報を確認 |
| POST | [`/invitations/{token}/accept`](recipients/invitation-accept-post.md) | 招待を受理 |
| DELETE | [`/recipients/{recipientId}`](recipients/recipient-delete.md) | 通知先との関係を解除 |
| GET | [`/recipients/defaults`](recipients/defaults-get.md) | デフォルト宛先を取得 |
| PUT | [`/recipients/defaults`](recipients/defaults-put.md) | デフォルト宛先を設定 |

招待URLは24時間有効で、一度だけ受理できます。
招待トークンは十分なランダム性を持たせ、サーバーではハッシュ化して保存します。
同じLINE通知先を複数のアプリ利用者が登録できる仕様です。

### 帰宅連絡

| メソッド | パス候補 | 概要 |
|---|---|---|
| POST | [`/home-notifications`](home-notifications/home-notifications-post.md) | 帰宅連絡を受け付け、非同期送信を開始 |
| GET | [`/home-notifications/{sendId}`](home-notifications/home-notifications-get.md) | 送信状態を取得 |
| POST | [`/home-notifications/{sendId}/ack`](home-notifications/home-notifications-ack-post.md) | 送信結果を確認したことを通知 |
| POST | [`/home-notifications/{sendId}/retry`](home-notifications/home-notifications-retry-post.md) | 失敗通知先を指定して手動再送 |

帰宅連絡本文・位置情報・自宅位置・予定・送信履歴はDBに永続保存しません。
再送に必要なデータは暗号化してRedisに一時保存します。
Redisの永続化・バックアップは行わないため、障害時に状態や一時データが失われる可能性があります。

送信状態の保持期間は未ACKで最大7日、再送データは最大24時間を基本とします。
ACK後は送信状態と関連する一時データを削除する方針です。
Redis障害後の状態照会やPub/Subメッセージの扱いは未決です。

### アプリ内通知

| メソッド | パス候補 | 概要 |
|---|---|---|
| GET | [`/notifications`](in-app-notifications/notifications-get.md) | 通知一覧を取得 |
| GET | [`/notifications/unread-count`](in-app-notifications/unread-count-get.md) | 未読件数を取得 |
| GET | [`/notifications/{notificationId}`](in-app-notifications/notification-get.md) | 通知詳細を取得し、自動既読にする |
| POST | [`/notifications/read-all`](in-app-notifications/read-all-post.md) | 通知を一括既読にする |
| DELETE | [`/notifications/{notificationId}`](in-app-notifications/notification-delete.md) | 通知を削除 |
| DELETE | [`/notifications`](in-app-notifications/notifications-delete.md) | 通知を一括削除 |

一覧は新しい順とし、種類・重要度・既読状態で絞り込みます。
通知検索は行いません。保存期間は30日です。

### LINE Webhook

| メソッド | パス候補 | 概要 |
|---|---|---|
| POST | [`/webhooks/line`](line-webhook/webhook-post.md) | LINEイベントを受け付ける |

受信した生のリクエスト本文を使って署名を検証し、イベントIDで重複処理を防止します。
イベント本文は保存せず、イベントIDは30日保持する方針です。
処理失敗時の応答と再配信の運用は未決です。

## 5. 認証・認可の共通方針

アプリ利用者向けAPIではBearer形式のAccess Tokenを使用する方針です。
Access Tokenは15分、Refresh Tokenは最大90日とし、Refresh Tokenは端末単位でローテーションします。
無効化済みRefresh Tokenの再利用を検知した場合は該当端末のセッションを失効させます。

各リソースへのアクセスでは、認証に加えて利用者本人の所有・関係を確認します。
リソースIDを知っていることだけで他利用者のデータへアクセスできないようにします。

LINE Loginの認可コードとPKCE verifierの受け渡し、招待受理の認証方法、アカウント削除状態照会用トークンの詳細は未決です。

## 6. 共通エラー形式

エラー応答はRFC 9457 Problem Detailsを基本とします。

実際に追加する拡張フィールドやエラーコード体系はAPI詳細設計で確定します。

サーバーで生成したリクエスト識別子は、レスポンス本文の`requestId`とレスポンスヘッダー`X-Request-ID`へ含めます。

```json
{
  "type": "about:blank",
  "title": "Request cannot be processed",
  "status": 409,
  "detail": "The requested operation conflicts with the current resource state.",
  "instance": "/home-notifications/example-id",
  "code": "RESOURCE_STATE_CONFLICT",
  "requestId": "example-request-id"
}
```

応答本文には内部例外、SQL、認証情報、シークレットなどを含めません。
フィールド単位の入力エラー表現、HTTPステータスとの対応、`detail`の公開範囲は未決です。

クライアント指定のリクエストIDを採用する場合は、文字種と長さを検証します。

採用しない場合はサーバーで推測困難な値を生成します。

## 7. 一覧・ページング・レート制限

一覧APIはカーソルページングを基本とします。
カーソル形式、最大ページサイズ、無効カーソルへの応答、同時更新時の一覧整合性は未決です。

レート制限は開発中は設けません。本番公開前に導入し、制御単位と数値は負荷試験等を踏まえて決定します。
制限超過時は429と`Retry-After`を返す方針です。

## 8. プライバシー・ログ

API処理では、帰宅連絡の本文、現在地、自宅位置、トークン、認証コードなどをログへ出力しません。

エラー応答にもこれらの機密値を含めません。

`requestId`を使ってAPI処理と非同期送信を追跡する方針です。

リクエストIDの形式、クライアント指定の可否、ログ保持期間は未決です。

## 9. 関連文書

- [バックエンド基本設計](../architecture/basic-design.md)
- [バックエンド詳細設計（ドラフト）](../architecture/detailed-design.md)
