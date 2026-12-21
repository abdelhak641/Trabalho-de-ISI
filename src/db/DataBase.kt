package db

import java.sql.DriverManager
import java.sql.Connection

object DataBase {
    private const val URL = "jdbc:postgresql://localhost:5432/Exames"
    private const val USER = "postgres"
    private const val PASSWORD = "9000"

    fun getConnection(): Connection = DriverManager.getConnection(URL, USER, PASSWORD)

    fun <T> withConnection(block: (Connection) -> T): T =
        DriverManager.getConnection(URL, USER, PASSWORD).use(block)

}