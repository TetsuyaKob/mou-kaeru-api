package com.github.tetsuyakob.moukaeruapi

import javax.sql.DataSource
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest

@SpringBootTest
class MouKaeruApplicationTests {

	@Autowired
	private lateinit var dataSource: DataSource

	@Autowired
	private lateinit var flyway: Flyway

	@Test
	fun embeddedPostgresStartsAndAppliesDatabaseMigrations() {
		dataSource.connection.use { connection ->
			assertEquals(14, connection.metaData.databaseMajorVersion)
			assertEquals(25, connection.metaData.databaseMinorVersion)
			assertTrue(connection.isValid(1))
		}
		assertEquals(8, flyway.info().applied().size)
	}

}
