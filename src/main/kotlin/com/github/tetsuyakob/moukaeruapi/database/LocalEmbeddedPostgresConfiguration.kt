package com.github.tetsuyakob.moukaeruapi.database

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile
import javax.sql.DataSource

@Configuration(proxyBeanMethods = false)
@Profile("local")
class LocalEmbeddedPostgresConfiguration {

	@Bean(destroyMethod = "close")
	fun embeddedPostgres(): EmbeddedPostgres = EmbeddedPostgres.builder().start()

	@Bean
	fun dataSource(embeddedPostgres: EmbeddedPostgres): DataSource =
		embeddedPostgres.postgresDatabase
}
