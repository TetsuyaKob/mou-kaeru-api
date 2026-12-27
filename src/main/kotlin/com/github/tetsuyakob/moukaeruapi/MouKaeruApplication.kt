package com.github.tetsuyakob.moukaeruapi

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class MouKaeruApplication

fun main(args: Array<String>) {
	runApplication<MouKaeruApplication>(*args)
}
