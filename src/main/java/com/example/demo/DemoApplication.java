package com.example.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// break down embeds for semantic search: now -> one embed per table, to do -> one embed per table + business needs (user for) + columns specific embed for each table. Filter by metadata fullname after semantic search to prevent duplications
// Optional : use LLM as last step to refine required tables
// add support of WITH statement for more complex queries generation
// support for additional aliasing for better semantic search
// optimization: use precalculated Maps with <stringTableName, TableNode> for fast search
// add local model for sql generation

@SpringBootApplication
public class DemoApplication {

	static void main(String[] args) {
		SpringApplication.run(DemoApplication.class, args);
	}

}


