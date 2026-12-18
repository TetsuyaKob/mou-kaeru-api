# バックエンド基本設計

## 1. 文書の目的

本書は、帰宅連絡アプリのバックエンドにおけるシステム構成、主要機能、データの扱い、外部サービスとの連携方針を定める基本設計書です。

APIの詳細なリクエスト・レスポンスや実装方式の詳細は、別途作成するAPI設計書・詳細設計書で定義します。DBの正式なテーブル定義はDB専用リポジトリを正とします。

仕様が未確定の箇所は「未決事項」として示し、確定事項として扱いません。

## 2. システム概要

利用者はスマートフォンアプリから帰宅連絡を送信します。

バックエンドは認証と通知先を確認し、必要に応じて移動時間を推定したうえで、LINE公式アカウントを通じて通知先へメッセージを送信します。

認証・通知先・アプリ内通知などの管理データはPostgreSQLに保存します。

帰宅連絡本文や位置情報などの一時データはデータベースに永続保存せず、再送に必要な間だけ暗号化してRedisに保持します。

## 3. 対象範囲と責務

### 本システムの対象

- LINE Loginを利用した認証とJWTによるAPI認証
- 端末・通知先・招待の管理
- 帰宅連絡の受付、ルート所要時間の推定、LINE通知
- LINE送信の自動再送・手動再送と送信状態の管理
- LINE Webhookの受信
- アプリ内通知の管理

### 対象外

- DB専用リポジトリが正とするテーブル定義、ER図、DDL、マイグレーション
- Flutterリポジトリが正とする画面、画面遷移、端末内データ管理、UI仕様
- FCMおよびOSプッシュ通知

## 4. システム構成

```mermaid
flowchart LR
    App[Flutterアプリ]
    Api[バックエンドAPI<br/>Kotlin / Spring Boot<br/>Cloud Run]
    Worker[送信処理<br/>Cloud Run]
    Db[(Neon PostgreSQL)]
    Redis[(Redis<br/>一時データ)]
    PubSub[Google Cloud Pub/Sub]
    LineLogin[LINE Login]
    LineMessaging[LINE Messaging API]
    LineWebhook[LINE Webhook]
    Routes[Google Routes API]
    KMS[Google Cloud KMS]
    Secrets[Google Cloud Secret Manager]

    App -->|API呼び出し| Api
    Api <--> Db
    Api -->|認証コード交換| LineLogin
    Api -->|所要時間照会| Routes
    Api -->|暗号化・一時保存| Redis
    Api -->|送信ジョブ発行| PubSub
    PubSub --> Worker
    Worker -->|一時データ取得| Redis
    Worker -->|メッセージ送信| LineMessaging
    LineWebhook -->|Webhookイベント| Api
    KMS -.->|鍵管理| Api
    KMS -.->|鍵管理| Worker
    Secrets -.->|シークレット供給| Api
    Secrets -.->|シークレット供給| Worker
```

### コンポーネントの責務

| コンポーネント | 主な責務 |
|---|---|
| Flutterアプリ | LINE Loginフローの開始、API利用、帰宅連絡の入力、送信状態・アプリ内通知の表示 |
| バックエンドAPI | 認証・認可、入力検証、DBアクセス、経路照会、送信受付、Webhook受付 |
| 送信処理 | Pub/Subのジョブを処理し、Redisの一時データを使ってLINE通知を送信・再送 |
| Neon PostgreSQL | 利用者、端末、通知先、招待、アプリ内通知などの永続データ |
| Redis | 暗号化された一時送信データおよび短期の送信処理状態 |
| Google Cloud Pub/Sub | 送信処理を非同期化するジョブ配信 |
| LINE Login | 利用者の本人認証 |
| LINE Messaging API | 通知先へのメッセージ送信 |
| Google Routes API | 複数移動手段の所要時間推定 |
| Google Cloud KMS | 暗号鍵の管理 |
| Google Cloud Secret Manager | 外部サービス資格情報等のシークレット管理 |

## 5. 主要処理

### 5.1 ログイン

1. FlutterアプリがLINE Loginを開始し、`state`、`nonce`、PKCE関連値を管理します。
2. 認可コードをバックエンドへ渡します。
3. バックエンドがLINEと認可コードを交換し、ID Tokenの署名、issuer、audience、有効期限、nonce等を検証します。
4. 検証後、アプリ利用者に対応するJWTを発行します。

ID TokenをどのAPI形式で受け渡すか、PKCE verifierの受け渡し・保護方法などはAPI詳細設計で定義します。

### 5.2 通知先の招待・登録

1. 認証済み利用者が招待を発行します。
2. 招待URLは24時間有効とし、招待トークンは十分なランダム性を持たせ、DBにはハッシュ化して保存します。
3. 招待を受け取った人がLINE Loginで本人確認し、招待を一度だけ受理します。
4. LINEのfollowイベントは受理処理と独立して冪等に扱います。イベントと招待の到着順に依存させません。

同一LINE通知先を複数のアプリ利用者が登録できる仕様です。永続データの一意制約は、LINEユーザーID単独ではなく利用者との関係を考慮して設計します。

### 5.3 帰宅連絡とLINE送信

1. アプリがメッセージ、通知先（またはデフォルト宛先の利用）、任意の現在地、自宅位置を送信します。

2. GPS取得は送信時に一度だけ行い、最大10秒で打ち切ります。取得できない場合は位置情報なしで続行します。

3. バックエンドは必要に応じてGoogle Routes APIにTRANSIT、DRIVE、WALK、BICYCLEの所要時間を照会します。

   最短時間の候補を採用し、同時間なら電車、車、自転車、徒歩の順とします。失敗した候補は除外し、全候補が失敗した場合は帰宅予定情報を付けません。到着予定時刻は5分単位に丸めます。

4. 通知先がリクエストで省略された場合は登録済みデフォルト宛先を利用し、指定されている場合は指定先だけに送る方針です。デフォルトがない場合の応答形式はAPI詳細設計で定義します。

5. バックエンドは送信処理に必要な一時データを暗号化してRedisに保存し、Pub/Subへ送信ジョブを発行します。

6. 送信処理がLINE Messaging APIを呼び出します。位置情報共有が有効な場合に限りLINE位置情報メッセージを送信します。

7. 送信状態を通知先ごとに管理し、アプリは3秒ごとに状態を確認します。

   アプリがバックグラウンドに移行した場合はポーリングを止め、復帰時に再開します。

8. アプリが結果を受信し、必要な手動再送信を開始した後にACKします。ACK後は送信状態を削除します。未ACK状態は最大7日でTTL削除します。

送信ごとに一意な`sendId`を発行します。

成功済み通知先への重複送信を避け、Pub/SubやCloud Runの重複実行に対する冪等性を確保します。具体的な状態遷移と冪等性キーの保存方式は詳細設計で定義します。

### 5.4 自動・手動再送

- 自動再送は一時的なLINE送信失敗のみ対象とし、初回送信1回に加えて最大3回、1分間隔で実行します。
- 自動再送では初回の本文、宛先、位置情報を維持し、GPSの再取得やルートの再計算は行いません。
- LINE Retry-Keyは通知先ごとに管理します。24時間を超えて結果不明の場合は自動再送を停止します。
- 手動再送は通常送信APIと分離し、失敗した通知先だけを対象に新しい`sendId`を発行する方針です。
- 手動再送でも初回内容を維持し、GPSの再取得やルートの再計算は行いません。
- 手動再送の回数は仕様上無制限ですが、元の再送用データがRedisに存在する期間（最大24時間）に限ります。

手動再送APIの具体的なパス、要求形式、認可、期限切れ時の応答は未決事項です。

### 5.5 LINE Webhook

- `/webhooks/line`で受信します。
- LINE署名は受信した生のリクエスト本文を使って検証します。
- 重複排除用イベントIDを30日保持します。
- イベント本文は保存しません。処理失敗イベントのローカル再実行は行わず、LINEの再配信および運用監視に委ねます。
- 失敗時のHTTP応答、再配信制御、監視・アラートの詳細は未決事項です。

### 5.6 アカウント削除

アカウント削除は非同期処理とし、受付時にセッションを失効させます。

削除状態の照会には短期の確認トークンを使う方針です。確認トークンの仕様、削除対象データ、処理失敗時の再開方法は詳細設計で定義します。

## 6. データ管理・保持

| データ | 保存先・保持方針 |
|---|---|
| 利用者・端末・Refresh Token | PostgreSQL。Refresh Tokenは端末単位で管理・ローテーション。ログアウト済み端末情報は必要最小限で90日保持 |
| 通知先・招待 | PostgreSQL。招待トークンはハッシュ化し、有効期限は24時間 |
| アプリ内通知 | PostgreSQL。30日間保持 |
| WebhookイベントID | PostgreSQL等の永続ストアで30日保持。イベント本文は保存しない |
| 帰宅連絡本文・位置情報・自宅位置・予定 | PostgreSQLに永続保存しない。再送処理に必要な間だけ暗号化してRedisに一時保存 |
| 送信状態 | Redisの短期状態として管理。ACK後に削除し、未確認状態は最大7日でTTL削除 |
| Redis上の再送データ | 最大24時間を想定。Redis永続化・バックアップなし |

帰宅連絡関連データはRedisで最大24時間保持し、ACK後に削除します。

通知状態・冪等性情報の保持期間や相互依存は、詳細設計で一貫性を確認します。

## 7. セキュリティ基本方針

- APIはJWTで認証し、利用者・端末・リソース所有者に基づいて認可します。
- LINE LoginのID Token検証、`state`、`nonce`、PKCEの責務とデータフローを明確にします。
- Webhookは署名検証後に処理し、イベントIDで重複を排除します。
- 招待トークンは十分なエントロピーを持たせ、ハッシュ化して保存します。
- 再送用一時データは暗号化し、鍵はGoogle Cloud KMSで管理します。鍵ローテーションは90日ごととし、必要な旧鍵を復号可能な期間保持します。
- APIキー等のシークレットはGoogle Cloud Secret Managerで管理し、ソースコードやログに含めません。
- メッセージ本文、位置情報、認証情報等の機密データをログへ出力しません。
- 本番公開前にレート制限を必須化します。制御単位・具体的な上限値は負荷試験等を踏まえて決定します。
- APIエラーはRFC 9457形式、一覧APIはカーソルページングを基本方針とします。

## 8. 可用性・障害時の基本方針

- Redisの永続化・バックアップは行いません。Redis障害や再起動で一時データが失われる可能性があります。
- Redisのみで送信状態と再送データを管理し、Redis障害・データ消失時の復旧保証は設けません。
- Redis障害中は新規帰宅連絡の受付を停止する方針です。
- 送信結果が不明な場合は、重複送信防止のため自動再送を停止します。
- Redisデータが失われた後のPub/SubメッセージのACK/DLQ、アプリに返す送信状態、利用者への再送案内は未決事項です。
- 外部サービスの一時障害に対するタイムアウト、サーキットブレーカー、監視・アラート、運用手順は未確定です。

## 9. APIの概要

バックエンドAPIは、スマートフォンアプリからの認証・管理・帰宅連絡を受け付け、外部サービスとの連携を行います。

| API領域 | 主な役割 |
|---|---|
| 認証・アカウント | LINE Login、トークン更新・失効、アカウント情報取得・削除 |
| 端末管理 | ログイン端末の確認・更新・削除 |
| 通知先管理 | 招待の発行・受理、通知先の登録・削除、デフォルト宛先の管理 |
| 帰宅連絡 | 連絡の受付、送信状態の確認・通知、受付結果の確認 |
| アプリ内通知 | 通知一覧・詳細・未読件数の取得、既読・削除 |
| LINE Webhook | LINEからのイベント受信と処理 |

手動再送信は通常送信とは独立したAPIとする方針ですが、具体的なエンドポイントや要求・応答は詳細設計で確定します。アプリ内通知には検索を設けず、種類・重要度・既読状態で絞り込みます。

各APIのエンドポイント、認証・認可、要求・応答、エラー形式、ページングなどの詳細は[詳細設計書](detailed-design.md)で定義します。

## 10. 技術構成

| 分類 | 技術 |
|---|---|
| 言語・フレームワーク | Kotlin、Spring Boot |
| データベース | Neon PostgreSQL |
| 一時データ | Redis |
| 非同期処理 | Google Cloud Pub/Sub |
| 実行環境 | Google Cloud Run |
| 認証 | LINE Login、JWT |
| メッセージ送信 | LINE Messaging API |
| ルート検索 | Google Routes API |
| 暗号鍵管理 | Google Cloud KMS |
| シークレット管理 | Google Cloud Secret Manager |
| 脆弱性検査 | Snyk Free |

## 11. 未決事項

次の項目は本書では確定せず、API詳細設計・DB連携設計・運用方針の検討で決定します。

1. 手動再送信APIのパス、要求・応答、認可、期限切れ時の扱い。
2. 端末登録APIの追加要否と「現在の端末」の特定方法。
3. 非同期アカウント削除の確認トークン仕様、削除対象、失敗時の再開方法。
4. Webhook処理失敗時の応答、LINE再配信、監視・運用方法。
5. Redisデータ消失時のPub/Subメッセージ処理、送信状態の表示、DLQ方針。
6. Redisの一時データと送信状態・冪等性情報の保持期間・整合性。
7. 各APIの認可、カーソルページング形式、入力制約、レート制限の具体値。
8. LINE Loginにおける認可コード交換とPKCE verifierの安全な受け渡し方法。
9. アカウント削除時の関連データ削除範囲と、外部サービス上の関係解除方法。
10. トランザクション境界、Pub/Sub発行との整合性、DB Repositoryの責務。

## 12. 関連文書

- [リポジトリREADME](../../README.md)
- [バックエンド要求仕様](../requirements/backend-requirements.md)
- [API概要](../api/api-overview.md)
- [認証・アカウントAPI詳細](../api/authentication/auth-line.md)
- [通知先・招待API詳細](../api/recipients/recipients-get.md)
- [帰宅連絡API詳細](../api/home-notifications/home-notifications-post.md)
- [アプリ内通知API詳細](../api/in-app-notifications/notifications-get.md)
- [DB接続仕様](../database-integration/database-connection.md)
- [Repository設計](../database-integration/repository-design.md)
- [トランザクション設計](../database-integration/transaction-design.md)
- [Redis連携設計](../external-services/redis.md)
- [Pub/Sub連携設計](../external-services/pub-sub.md)
- [LINE Login連携設計](../external-services/line-login.md)
- [LINE Messaging API連携設計](../external-services/line-messaging-api.md)
- [Google Routes API連携設計](../external-services/google-routes-api.md)
- [認証セキュリティ設計](../security/authentication.md)
- [認可設計](../security/authorization.md)
- [データ保護設計](../security/data-protection.md)
- [脆弱性管理](../security/vulnerability-management.md)
- [アーキテクチャ決定記録](../decisions/architecture-decision-records.md)
- [バックエンド詳細設計（ドラフト）](detailed-design.md)
