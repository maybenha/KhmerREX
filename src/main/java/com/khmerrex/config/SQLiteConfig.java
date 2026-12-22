// package com.khmerrex.config;

// import org.springframework.beans.factory.annotation.Value;
// import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
// import org.springframework.context.annotation.Bean;
// import org.springframework.context.annotation.Configuration;
// import org.sqlite.SQLiteDataSource;

// import javax.sql.DataSource;
// import java.io.File;

// @Configuration
// @ConditionalOnProperty(name = "khmerrex.sqlite.enabled", havingValue = "true")
// public class SQLiteConfig {

//     @Value("${khmerrex.sqlite.path:./data/khmerrex_local.db}")
//     private String sqlitePath;

//     @Bean(name = "sqliteDataSource")
//     public DataSource sqliteDataSource() {
//         File parent = new File(sqlitePath).getParentFile();
//         if (parent != null && !parent.exists()) parent.mkdirs();

//         SQLiteDataSource ds = new SQLiteDataSource();
//         ds.setUrl("jdbc:sqlite:" + sqlitePath);
//         return ds;
//     }
// }