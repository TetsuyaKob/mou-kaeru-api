# バックエンド設計書

このディレクトリでは、帰宅連絡アプリのバックエンドに関する要求、設計、API契約、外部サービス連携、セキュリティ、運用の文書を管理します。

文書に「未決」「ドラフト」と記載した事項は確定仕様ではありません。

DBの正式なテーブル定義、ER図、DDL、マイグレーションはDB専用リポジトリを正とします。

Flutterの画面、画面遷移、端末内データ管理、UI仕様はFlutterリポジトリを正とします。

テスト方針・戦略の文書は未作成です。

## 文書一覧

| 分類 | 文書 |
|---|---|
| 要求 | [バックエンド要求仕様](requirements/backend-requirements.md) |
| アーキテクチャ | [バックエンド基本設計](architecture/basic-design.md)、[バックエンド詳細設計](architecture/detailed-design.md) |
| API | [API概要](api/api-overview.md)、[認証・アカウント](api/authentication/auth-line.md)、[端末](api/devices/devices-get.md)、[通知先](api/recipients/recipients-get.md)、[帰宅連絡](api/home-notifications/home-notifications-post.md)、[アプリ内通知](api/in-app-notifications/notifications-get.md)、[LINE Webhook](api/line-webhook/webhook-post.md) |
| DB連携 | [DB接続仕様](database-integration/database-connection.md)、[Repository設計](database-integration/repository-design.md)、[トランザクション設計](database-integration/transaction-design.md) |
| 外部サービス | [LINE Login](external-services/line-login.md)、[LINE Messaging API](external-services/line-messaging-api.md)、[Google Routes API](external-services/google-routes-api.md)、[Redis](external-services/redis.md)、[Google Cloud Pub/Sub](external-services/pub-sub.md) |
| セキュリティ | [認証](security/authentication.md)、[認可](security/authorization.md)、[データ保護](security/data-protection.md)、[脆弱性管理](security/vulnerability-management.md) |
| 設計判断 | [アーキテクチャ決定記録](decisions/architecture-decision-records.md) |

## 文書の更新

API契約、外部サービス仕様、データ保持、セキュリティ、運用方針に影響する変更では、実装と関連文書を同じPull Requestで更新します。

DB専用リポジトリまたはFlutterリポジトリの変更がバックエンド契約に影響する場合は、連携仕様を本リポジトリにも反映します。

運用設計書は未確定のため、`operations/`配下の文書はまだ作成していません。
