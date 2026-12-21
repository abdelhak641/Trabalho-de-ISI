package repo

import db.DataBase
import java.math.BigDecimal
import java.sql.Connection
import java.sql.ResultSet
import java.sql.SQLException

data class Local(
    val idLocal: Int,
    val escola: String,
    val sala: String,
    val dataExame: String,
    val disciplina: String,
    val fase: String
)

data class Tabela(
    val cabecalhos: List<String>,
    val linhas: List<List<String>>
)

object Search {

    // =========================================================
    // Helpers de leitura e formatação
    // =========================================================
    private fun lerTabela(rs: ResultSet): Tabela {
        val meta = rs.metaData
        val n = meta.columnCount
        val cabecalhos = (1..n).map { meta.getColumnLabel(it) }
        val linhas = mutableListOf<List<String>>()
        while (rs.next()) {
            linhas.add((1..n).map { i ->
                val v = rs.getObject(i)
                when (v) {
                    null -> "[null]"
                    is BigDecimal -> v.setScale(2).toPlainString()
                    else -> v.toString()
                }
            })
        }
        return Tabela(cabecalhos, linhas)
    }

    // =========================================================
    // Listas para o menu / validação de X
    // =========================================================
    fun locais(): List<Local> =
        DataBase.withConnection { con ->
            con.prepareStatement("""
                SELECT l.IdLocal, i.Nome, l.Designacao, l.DataExame, d.Designacao, p.Fase
                FROM LOCAL_EXAME l
                JOIN INSTITUICAO i ON i.IdInstituicao = l.IdInstituicao
                JOIN PROVA p       ON p.IdProva = l.IdProva
                JOIN DISCIPLINA d  ON d.Codigo = p.Codigo
                ORDER BY l.IdLocal
            """.trimIndent()).use { ps ->
                ps.executeQuery().use { rs ->
                    val lista = mutableListOf<Local>()
                    while (rs.next()) {
                        lista.add(
                            Local(
                                idLocal = rs.getInt(1),
                                escola = rs.getString(2),
                                sala = rs.getString(3),
                                dataExame = rs.getDate(4).toString(),
                                disciplina = rs.getString(5),
                                fase = rs.getString(6)
                            )
                        )
                    }
                    lista
                }
            }
        }

    fun disciplinas(): List<Pair<Int, String>> =
        DataBase.withConnection { con ->
            con.prepareStatement("SELECT Codigo, Designacao FROM DISCIPLINA ORDER BY Codigo").use { ps ->
                ps.executeQuery().use { rs ->
                    buildList { while (rs.next()) add(rs.getInt(1) to rs.getString(2)) }
                }
            }
        }

    fun alunos(): List<Pair<Int, String>> =
        DataBase.withConnection { con ->
            con.prepareStatement("""
                SELECT a.Cc, u.Nome
                FROM ALUNO a JOIN UTILIZADOR u ON u.Cc = a.Cc
                ORDER BY a.Cc
            """.trimIndent()).use { ps ->
                ps.executeQuery().use { rs ->
                    buildList { while (rs.next()) add(rs.getInt(1) to rs.getString(2)) }
                }
            }
        }

    fun professores(): List<Triple<Int, String, Int?>> =
        DataBase.withConnection { con ->
            con.prepareStatement("""
                SELECT p.Cc, u.Nome, p.IdInstituicao
                FROM PROFESSOR p JOIN UTILIZADOR u ON u.Cc = p.Cc
                ORDER BY p.Cc
            """.trimIndent()).use { ps ->
                ps.executeQuery().use { rs ->
                    val out = mutableListOf<Triple<Int, String, Int?>>()
                    while (rs.next()) {
                        val inst = rs.getInt(3)
                        out.add(Triple(rs.getInt(1), rs.getString(2), if (rs.wasNull()) null else inst))
                    }
                    out
                }
            }
        }

    fun provasPrimeiraFase(): List<Pair<Int, String>> =
        DataBase.withConnection { con ->
            con.prepareStatement("""
                SELECT p.IdProva, d.Designacao
                FROM PROVA p JOIN DISCIPLINA d ON d.Codigo = p.Codigo
                WHERE p.Fase = '1a Fase'
                ORDER BY p.IdProva
            """.trimIndent()).use { ps ->
                ps.executeQuery().use { rs ->
                    buildList { while (rs.next()) add(rs.getInt(1) to rs.getString(2)) }
                }
            }
        }

    fun existeAluno(cc: Int): Boolean = DataBase.withConnection { con ->
        con.prepareStatement("SELECT 1 FROM ALUNO WHERE Cc = ?").use { ps ->
            ps.setInt(1, cc); ps.executeQuery().use { it.next() }
        }
    }

    fun existeProfessor(cc: Int): Boolean = DataBase.withConnection { con ->
        con.prepareStatement("SELECT 1 FROM PROFESSOR WHERE Cc = ?").use { ps ->
            ps.setInt(1, cc); ps.executeQuery().use { it.next() }
        }
    }

    fun existeLocal(idLocal: Int): Boolean = DataBase.withConnection { con ->
        con.prepareStatement("SELECT 1 FROM LOCAL_EXAME WHERE IdLocal = ?").use { ps ->
            ps.setInt(1, idLocal); ps.executeQuery().use { it.next() }
        }
    }

    fun existeDisciplina(codigo: Int): Boolean = DataBase.withConnection { con ->
        con.prepareStatement("SELECT 1 FROM DISCIPLINA WHERE Codigo = ?").use { ps ->
            ps.setInt(1, codigo); ps.executeQuery().use { it.next() }
        }
    }

    fun existeProva1aFase(idProva: Int): Boolean = DataBase.withConnection { con ->
        con.prepareStatement("SELECT 1 FROM PROVA WHERE IdProva = ? AND Fase = '1a Fase'").use { ps ->
            ps.setInt(1, idProva); ps.executeQuery().use { it.next() }
        }
    }

    // =========================================================
    // a) Alunos com escolas e cursos
    // =========================================================
    fun queryA(): Tabela = DataBase.withConnection { con ->
        con.prepareStatement("""
            SELECT a.Cc AS cc, u.Nome AS aluno, i.Nome AS escola, c.Nome AS curso
            FROM ALUNO a
            JOIN UTILIZADOR u  ON u.Cc = a.Cc
            JOIN INSTITUICAO i ON i.IdInstituicao = a.IdInstituicao
            JOIN CURSO c       ON c.IdCurso = a.IdCurso
            ORDER BY a.Cc
        """.trimIndent()).use { ps -> ps.executeQuery().use { lerTabela(it) } }
    }

    // =========================================================
    // b) Exames realizados na 1ª fase
    // =========================================================
    fun queryB(): Tabela = DataBase.withConnection { con ->
        con.prepareStatement("""
            SELECT e.IdExame AS id_exame, a.Cc AS cc, u.Nome AS aluno,
                   d.Designacao AS disciplina, p.Fase AS fase, i.Nome AS escola,
                   l.Designacao AS sala, (l.DataExame + l.Hora) AS data_hora
            FROM EXAME e
            JOIN ALUNO a       ON a.Cc = e.Cc
            JOIN UTILIZADOR u  ON u.Cc = a.Cc
            JOIN PROVA p       ON p.IdProva = e.IdProva
            JOIN DISCIPLINA d  ON d.Codigo = p.Codigo
            JOIN LOCAL_EXAME l ON l.IdLocal = e.IdLocal
            JOIN INSTITUICAO i ON i.IdInstituicao = l.IdInstituicao
            WHERE p.Fase = '1a Fase' AND e.Estado = 'REALIZADO'
            ORDER BY e.IdExame
        """.trimIndent()).use { ps -> ps.executeQuery().use { lerTabela(it) } }
    }

    // =========================================================
    // c) Alunos que realizaram exame no local X + vigilantes
    // =========================================================
    fun queryC(idLocal: Int): Tabela = DataBase.withConnection { con ->
        con.prepareStatement("""
            SELECT a.Cc AS cc_aluno, ua.Nome AS aluno,
                   v.Cc AS cc_vigilante, uv.Nome AS vigilante
            FROM EXAME e
            JOIN ALUNO a       ON a.Cc = e.Cc
            JOIN UTILIZADOR ua ON ua.Cc = a.Cc
            JOIN VIGIA vg      ON vg.IdLocal = e.IdLocal
            JOIN VIGILANTE v   ON v.Cc = vg.Cc
            JOIN UTILIZADOR uv ON uv.Cc = v.Cc
            WHERE e.IdLocal = ? AND e.Estado = 'REALIZADO'
            ORDER BY a.Cc, v.Cc
        """.trimIndent()).use { ps ->
            ps.setInt(1, idLocal)
            ps.executeQuery().use { lerTabela(it) }
        }
    }

    // =========================================================
    // d) Alunos que faltaram (ordem decrescente de faltas)
    // =========================================================
    fun queryD(): Tabela = DataBase.withConnection { con ->
        con.prepareStatement("""
            SELECT a.Cc AS cc, u.Nome AS aluno, COUNT(*) AS num_faltas
            FROM EXAME e
            JOIN ALUNO a      ON a.Cc = e.Cc
            JOIN UTILIZADOR u ON u.Cc = a.Cc
            WHERE e.Estado = 'FALTOU'
            GROUP BY a.Cc, u.Nome
            ORDER BY num_faltas DESC, a.Cc DESC
        """.trimIndent()).use { ps -> ps.executeQuery().use { lerTabela(it) } }
    }

    // =========================================================
    // e) Alunos que faltaram a um exame X da 1ª fase
    // =========================================================
    fun queryE(idProva: Int): Tabela = DataBase.withConnection { con ->
        con.prepareStatement("""
            SELECT a.Cc AS cc, u.Nome AS aluno
            FROM EXAME e
            JOIN ALUNO a      ON a.Cc = e.Cc
            JOIN UTILIZADOR u ON u.Cc = a.Cc
            JOIN PROVA p      ON p.IdProva = e.IdProva
            WHERE e.Estado = 'FALTOU'
              AND p.IdProva = ?
              AND p.Fase = '1a Fase'
            ORDER BY a.Cc
        """.trimIndent()).use { ps ->
            ps.setInt(1, idProva)
            ps.executeQuery().use { lerTabela(it) }
        }
    }

    // =========================================================
    // f) Professores: criador / vigilante / classificador
    // =========================================================
    fun queryF(): Tabela = DataBase.withConnection { con ->
        con.prepareStatement("""
            SELECT p.Cc AS cc, u.Nome AS professor,
                   COUNT(DISTINCT cr.IdProva) AS provas_criador,
                   COUNT(DISTINCT v.IdLocal)  AS provas_vigilante,
                   COUNT(DISTINCT r.IdProva)  AS provas_classificador
            FROM PROFESSOR p
            JOIN UTILIZADOR u ON u.Cc = p.Cc
            LEFT JOIN CRIA cr     ON cr.Cc = p.Cc
            LEFT JOIN VIGIA v     ON v.Cc = p.Cc
            LEFT JOIN RESPOSTA r  ON r.CcClassificador = p.Cc
            GROUP BY p.Cc, u.Nome
            ORDER BY p.Cc
        """.trimIndent()).use { ps -> ps.executeQuery().use { lerTabela(it) } }
    }

    // =========================================================
    // g) Alunos que responderam a todas as perguntas (disciplina X, 1ª fase)
    // =========================================================
    fun queryG(codDisciplina: Int): Tabela = DataBase.withConnection { con ->
        con.prepareStatement("""
            SELECT a.Cc AS cc, u.Nome AS aluno
            FROM EXAME e
            JOIN ALUNO a      ON a.Cc = e.Cc
            JOIN UTILIZADOR u ON u.Cc = a.Cc
            JOIN PROVA p      ON p.IdProva = e.IdProva
            WHERE p.Codigo = ?
              AND p.Fase = '1a Fase'
              AND e.Estado = 'REALIZADO'
              AND NOT EXISTS (
                  SELECT 1 FROM PERGUNTA pe
                  WHERE pe.IdProva = e.IdProva
                    AND NOT EXISTS (
                        SELECT 1 FROM RESPOSTA r
                        WHERE r.IdExame = e.IdExame
                          AND r.IdProva = e.IdProva
                          AND r.NumPergunta = pe.NumPergunta
                    )
              )
            ORDER BY a.Cc
        """.trimIndent()).use { ps ->
            ps.setInt(1, codDisciplina)
            ps.executeQuery().use { lerTabela(it) }
        }
    }

    // =========================================================
    // h) Respostas ainda não corrigidas
    // =========================================================
    fun queryH(): Tabela = DataBase.withConnection { con ->
        con.prepareStatement("""
            SELECT r.IdExame AS id_exame, u.Nome AS aluno, d.Designacao AS disciplina,
                   r.NumPergunta AS num_pergunta, r.URL AS url_imagem,
                   r.CcClassificador AS cc_classificador, uc.Nome AS professor_classificador
            FROM RESPOSTA r
            JOIN EXAME e      ON e.IdExame = r.IdExame AND e.IdProva = r.IdProva
            JOIN ALUNO a      ON a.Cc = e.Cc
            JOIN UTILIZADOR u ON u.Cc = a.Cc
            JOIN PROVA p      ON p.IdProva = r.IdProva
            JOIN DISCIPLINA d ON d.Codigo = p.Codigo
            JOIN UTILIZADOR uc ON uc.Cc = r.CcClassificador
            WHERE r.Nota IS NULL
            ORDER BY r.IdExame, r.NumPergunta DESC
        """.trimIndent()).use { ps -> ps.executeQuery().use { lerTabela(it) } }
    }

    // =========================================================
    // i) Exames realizados de um aluno X + nota final se existir
    // =========================================================
    fun queryI(ccAluno: Int): Tabela = DataBase.withConnection { con ->
        con.prepareStatement("""
            SELECT e.IdExame AS id_exame, d.Designacao AS disciplina, p.Fase AS fase,
                   CASE
                     WHEN EXISTS (
                         SELECT 1 FROM RESPOSTA r
                         WHERE r.IdExame = e.IdExame AND r.Nota IS NULL
                     ) THEN NULL
                     ELSE (
                         SELECT SUM(r.Nota) FROM RESPOSTA r
                         WHERE r.IdExame = e.IdExame AND r.IdProva = e.IdProva
                     )
                   END::numeric(5,2) AS nota_final
            FROM EXAME e
            JOIN PROVA p      ON p.IdProva = e.IdProva
            JOIN DISCIPLINA d ON d.Codigo = p.Codigo
            WHERE e.Cc = ? AND e.Estado = 'REALIZADO'
            ORDER BY e.IdExame
        """.trimIndent()).use { ps ->
            ps.setInt(1, ccAluno)
            ps.executeQuery().use { lerTabela(it) }
        }
    }

    // =========================================================
    // j) Alunos e disciplinas com nota superior à média (1ª fase)
    // =========================================================
    fun queryJ(): Tabela = DataBase.withConnection { con ->
        con.prepareStatement("""
            WITH notas_exame AS (
                SELECT e.IdExame, e.Cc, p.Codigo, p.Fase, SUM(r.Nota) AS nota
                FROM EXAME e
                JOIN PROVA p    ON p.IdProva = e.IdProva
                JOIN RESPOSTA r ON r.IdExame = e.IdExame AND r.IdProva = e.IdProva
                WHERE p.Fase = '1a Fase' AND e.Estado = 'REALIZADO'
                GROUP BY e.IdExame, e.Cc, p.Codigo, p.Fase
                HAVING COUNT(*) FILTER (WHERE r.Nota IS NULL) = 0
            ),
            medias AS (
                SELECT Codigo, AVG(nota) AS media
                FROM notas_exame
                GROUP BY Codigo
            )
            SELECT ne.Cc AS cc, u.Nome AS aluno, d.Designacao AS disciplina,
                   ne.Fase AS fase, ne.nota::numeric(5,2) AS nota_aluno
            FROM notas_exame ne
            JOIN medias m     ON m.Codigo = ne.Codigo
            JOIN UTILIZADOR u ON u.Cc = ne.Cc
            JOIN DISCIPLINA d ON d.Codigo = ne.Codigo
            WHERE ne.nota > m.media
            ORDER BY ne.Cc, d.Designacao
        """.trimIndent()).use { ps -> ps.executeQuery().use { lerTabela(it) } }
    }

    // =========================================================
    // k) Ranking escolas por média de 1ª fase numa disciplina X
    // =========================================================
    fun queryK(codDisciplina: Int): Tabela = DataBase.withConnection { con ->
        con.prepareStatement("""
            WITH notas_escola AS (
                SELECT e.IdExame, e.IdInstituicao, SUM(r.Nota) AS total
                FROM EXAME e
                JOIN PROVA p    ON p.IdProva = e.IdProva
                JOIN RESPOSTA r ON r.IdExame = e.IdExame AND r.IdProva = e.IdProva
                WHERE p.Fase = '1a Fase'
                  AND p.Codigo = ?
                  AND e.Estado = 'REALIZADO'
                GROUP BY e.IdExame, e.IdInstituicao
                HAVING COUNT(*) FILTER (WHERE r.Nota IS NULL) = 0
            )
            SELECT i.Nome AS escola,
                   ROUND(AVG(ne.total), 2)::numeric(5,2) AS media_disciplina_1a_fase
            FROM notas_escola ne
            JOIN INSTITUICAO i ON i.IdInstituicao = ne.IdInstituicao
            GROUP BY i.IdInstituicao, i.Nome
            ORDER BY media_disciplina_1a_fase DESC
        """.trimIndent()).use { ps ->
            ps.setInt(1, codDisciplina)
            ps.executeQuery().use { lerTabela(it) }
        }
    }

    // =========================================================
    // 12) Associar professor X como vigilante do local Y
    // Respeita:
    //  - existência do professor e do local
    //  - RG08 (1.ª parte): mesma instituição do local de prova
    //  - RG08 (2.ª parte): professor NÃO habilitado na disciplina da prova
    // =========================================================
    fun associarVigilante(ccProfessor: Int, idLocal: Int): String =
        DataBase.withConnection { con ->
            con.autoCommit = false
            try {
                val idInstProf = getInstituicaoProfessor(con, ccProfessor)
                if (idInstProf == null) {
                    con.rollback()
                    return@withConnection "ERRO: Professor $ccProfessor não existe ou não tem instituição."
                }

                val infoLocal = getInstituicaoECodigoLocal(con, idLocal)
                if (infoLocal == null) {
                    con.rollback()
                    return@withConnection "ERRO: Local de prova $idLocal não existe."
                }
                val idInstLocal = infoLocal.first
                val codDisciplina = infoLocal.second

                // RG08 1.ª parte: mesma instituição
                if (idInstProf != idInstLocal) {
                    con.rollback()
                    return@withConnection "ERRO (RG08): O professor tem de lecionar na mesma instituição do local de prova."
                }

                // RG08 2.ª parte: não pode estar habilitado na disciplina da prova
                if (estaHabilitado(con, ccProfessor, codDisciplina)) {
                    con.rollback()
                    return@withConnection "ERRO (RG08): O professor está habilitado na disciplina da prova e não pode ser vigilante."
                }

                if (jaVigia(con, ccProfessor, idLocal)) {
                    con.rollback()
                    return@withConnection "ERRO: O professor já é vigilante neste local."
                }

                if (conflitoHorario(con, ccProfessor, idLocal)) {
                    con.rollback()
                    return@withConnection "ERRO: O professor já vigia outro local no mesmo dia/hora."
                }

                // Garantir subentidade VIGILANTE
                con.prepareStatement("""
                    INSERT INTO VIGILANTE (Cc)
                    SELECT ? WHERE NOT EXISTS (SELECT 1 FROM VIGILANTE WHERE Cc = ?)
                """.trimIndent()).use { ps ->
                    ps.setInt(1, ccProfessor)
                    ps.setInt(2, ccProfessor)
                    ps.executeUpdate()
                }

                // Inserir em VIGIA
                con.prepareStatement("""
                    INSERT INTO VIGIA (Cc, IdLocal, IdInstituicao)
                    VALUES (?, ?, ?)
                """.trimIndent()).use { ps ->
                    ps.setInt(1, ccProfessor)
                    ps.setInt(2, idLocal)
                    ps.setInt(3, idInstProf)
                    ps.executeUpdate()
                }

                con.commit()
                "SUCESSO: Professor $ccProfessor associado como vigilante do local $idLocal."
            } catch (e: SQLException) {
                con.rollback()
                "ERRO SQL: ${e.message}"
            } finally {
                con.autoCommit = true
            }
        }

    // =========================================================
    // Helpers privados para validação da opção 12
    // =========================================================
    private fun getInstituicaoProfessor(con: Connection, cc: Int): Int? =
        con.prepareStatement("SELECT IdInstituicao FROM PROFESSOR WHERE Cc = ?").use { ps ->
            ps.setInt(1, cc)
            ps.executeQuery().use { rs -> if (rs.next()) rs.getInt(1) else null }
        }

    private fun getInstituicaoECodigoLocal(con: Connection, idLocal: Int): Pair<Int, Int>? =
        con.prepareStatement("""
            SELECT l.IdInstituicao, p.Codigo
            FROM LOCAL_EXAME l
            JOIN PROVA p ON p.IdProva = l.IdProva
            WHERE l.IdLocal = ?
        """.trimIndent()).use { ps ->
            ps.setInt(1, idLocal)
            ps.executeQuery().use { rs ->
                if (rs.next()) rs.getInt(1) to rs.getInt(2) else null
            }
        }

    private fun estaHabilitado(con: Connection, cc: Int, codDisciplina: Int): Boolean =
        con.prepareStatement("""
            SELECT 1 FROM HABILITADO_EM WHERE Cc = ? AND Codigo = ?
        """.trimIndent()).use { ps ->
            ps.setInt(1, cc)
            ps.setInt(2, codDisciplina)
            ps.executeQuery().use { it.next() }
        }

    private fun jaVigia(con: Connection, cc: Int, idLocal: Int): Boolean =
        con.prepareStatement("SELECT 1 FROM VIGIA WHERE Cc = ? AND IdLocal = ?").use { ps ->
            ps.setInt(1, cc); ps.setInt(2, idLocal)
            ps.executeQuery().use { it.next() }
        }

    private fun conflitoHorario(con: Connection, cc: Int, idLocal: Int): Boolean =
        con.prepareStatement("""
            SELECT 1
            FROM VIGIA vg
            JOIN LOCAL_EXAME l1 ON l1.IdLocal = vg.IdLocal
            JOIN LOCAL_EXAME l2 ON l2.IdLocal = ?
            WHERE vg.Cc = ?
              AND l1.IdLocal <> l2.IdLocal
              AND l1.DataExame = l2.DataExame
              AND l1.Hora = l2.Hora
        """.trimIndent()).use { ps ->
            ps.setInt(1, idLocal); ps.setInt(2, cc)
            ps.executeQuery().use { it.next() }
        }
}