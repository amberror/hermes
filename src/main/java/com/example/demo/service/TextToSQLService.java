package com.example.demo.service;

import java.util.List;

public interface TextToSQLService {

    String convertTextToSQL(String text, List<String> tablesContext);

}
