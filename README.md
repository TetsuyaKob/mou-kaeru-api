# 帰宅連絡アプリAPI

## サービス概要

本システムは、利用者が外出先から帰宅連絡を行い、登録した家族や関係者へLINEで予定を共有するサービスを支えるAPIです。
帰宅連絡の送信、通知先の管理、移動時間の推定を通じて、日常の連絡を簡潔に行える仕組みを提供します。

本リポジトリでは、スマートフォンアプリと外部サービスをつなぐAPIおよびサーバー処理を管理します。

## 提供する機能

- LINE Loginを利用した利用者認証
- 招待URLを通じた通知先の登録・管理
- 帰宅連絡の受付と、LINE公式アカウント経由での通知
- Google Routes APIを利用した移動時間の推定
- 一時的な送信エラーに対する自動再送信、および利用者による手動再送信
- ログイン通知やセキュリティ警告などのアプリ内通知

アプリ内通知はアプリ起動中に取得する方式とし、FCMなどのプッシュ通知は使用しません。

## システムの流れ

```mermaid
flowchart LR
    App[スマートフォンアプリ]
    Api[バックエンド API<br/>Cloud Run]
    Db[(Neon PostgreSQL<br/>永続データ)]
    Redis[(Redis<br/>暗号化した一時送信データ)]
    PubSub[Google Cloud Pub/Sub]
    Worker[バックエンド送信処理<br/>Cloud Run]
    Routes[Google Routes API]
    Line[LINE Messaging API]
    Recipient[登録済み通知先]

    App -->|API リクエスト| Api
    Api <--> Db
    Api -->|必要に応じて経路・所要時間を照会| Routes
    Api -->|送信データを一時保存| Redis
    Api -->|送信ジョブ| PubSub
    PubSub --> Worker
    Worker -->|送信データを取得| Redis
    Worker --> Line
    Line --> Recipient
```

## システム構成

| 分類 | 採用技術 |
|---|---|
| アプリケーション | Kotlin、Spring Boot |
| データベース | Neon PostgreSQL |
| 一時データ・キャッシュ | Redis |
| 非同期処理 | Google Cloud Pub/Sub |
| 実行環境 | Google Cloud Run |
| 認証 | LINE Login、JWT |
| LINE通知 | LINE Messaging API |
| 移動時間の推定 | Google Routes API |
| 暗号鍵・シークレット管理 | Google Cloud KMS、Google Cloud Secret Manager |

## データ管理の方針

利用者のプライバシーに配慮し、帰宅連絡の本文、位置情報、自宅位置、帰宅予定および送信履歴はデータベースに永続保存しません。
再送処理に必要な情報は暗号化してRedisに一時保存します。
Redisの永続化・バックアップは行わない方針のため、障害時には一時データが失われる可能性があります。

## リポジトリの責務

- **本リポジトリ**：バックエンドAPI、サーバー処理、外部サービス連携
- **DB専用リポジトリ**：正式なテーブル定義、ER図、DDL、マイグレーション
- **Flutterリポジトリ**：アプリ画面、画面遷移、端末内データ管理、UI仕様

バックエンドの基本設計は[基本設計書](docs/architecture/basic-design.md)で管理します。

設計書の一覧は[docs/README.md](docs/README.md)を参照してください。

## 開発・変更管理

Git Flowをベースに運用します。

- `main`：本番リリース用。
  `release/*` または `hotfix/*` からPull Requestで変更を取り込みます。
- `develop`：開発内容の統合先。
  `feature/*` からPull Requestで変更を取り込みます。
- `feature/*`：`develop` から作成します。
  開発完了後に `develop` へPull Requestを作成します。
- `release/*`：`develop` から作成します。
  リリース準備後に `main` と `develop` へ変更を反映します。
- `hotfix/*`：`main` から作成します。
  緊急修正後に `main` と `develop` へ変更を反映します。

`main` と `develop` への変更はPull Request経由とし、変更時は[Pull Requestテンプレート](.github/PULL_REQUEST_TEMPLATE.md)を使用します。

ビルドとテストにはGradle Wrapperを使用します。

```powershell
.\gradlew.bat test
```

### ローカルDBとテスト

アプリケーションは既定で`local`プロファイルを使用し、Embedded PostgreSQLを起動します。FlywayがDBリポジトリのマイグレーションJARを適用します。Neonへ接続する場合は`SPRING_PROFILES_ACTIVE=neon`と`DB_URL`、`DB_USERNAME`、`DB_PASSWORD`を設定してください。

DBマイグレーションJARの取得にはGitHub Packagesの認証が必要です。ローカルではPersonal Access Token (classic) に`read:packages`を付与し、ユーザーのGradle設定（`%USERPROFILE%\.gradle\gradle.properties`）へ次を記載してください。トークンをリポジトリへ保存しないでください。

```properties
gpr.user=<GitHubユーザー名>
gpr.key=<read:packages権限のPAT>
```

## 脆弱性診断

Kotlin/JVM依存関係の診断にはSnyk CLIを使用します。

```powershell
npm install --global snyk
snyk auth
.\gradlew.bat test
snyk test --all-projects --severity-threshold=high
```

GitHub Actionsでは`SNYK_TOKEN`をリポジトリまたはOrganizationのActionsシークレットとして登録すると、
Pull Requestと`main`・`develop`へのpush時にHigh/Critical以上の脆弱性を検査します。

ローカルではコミット時にもSnyk診断を実行します。
High/Criticalが検出されるか、Snyk CLIが未認証の場合はコミットを中止します。
クローン後に一度、次のコマンドでフックを有効にしてください。

```powershell
git config core.hooksPath .githooks
```
