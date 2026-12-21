import repo.Search
import repo.Tabela

fun imprimirTabela(t: Tabela) {
    if (t.linhas.isEmpty()) {
        println("Nenhum resultado encontrado.")
        return
    }
    val larguras = t.cabecalhos.indices.map { i ->
        maxOf(
            t.cabecalhos[i].length,
            t.linhas.maxOfOrNull { it[i].length } ?: 0
        )
    }
    fun linha(vals: List<String>) =
        vals.mapIndexed { i, v -> v.padEnd(larguras[i]) }.joinToString(" | ")

    println(linha(t.cabecalhos))
    println(larguras.joinToString("-+-") { "-".repeat(it) })
    t.linhas.forEach { println(linha(it)) }
    println("\n${t.linhas.size} resultado(s).\n")
}

fun lerInt(msg: String): Int {
    while (true) {
        print(msg)
        val v = readlnOrNull()?.trim()?.toIntOrNull()
        if (v != null) return v
        println("Introduza um número inteiro válido.")
    }
}

fun main() {
    while (true) {
        println("""
            ===== Sistema de Apoio aos Exames =====
            1  - (a) Alunos com escolas e cursos
            2  - (b) Exames realizados na 1 fase
            3  - (c) Alunos num local de prova X + vigilantes
            4  - (d) Alunos que faltaram (ordem decrescente)
            5  - (e) Alunos que faltaram a exame X da 1 fase
            6  - (f) Estatisticas dos professores
            7  - (g) Alunos que responderam a tudo (disciplina X)
            8  - (h) Respostas ainda nao corrigidas
            9  - (i) Exames de um aluno X + nota final
            10 - (j) Notas superiores a media da disciplina (1 fase)
            11 - (k) Ranking de escolas por disciplina X (1 fase)
            12 - Associar professor X como vigilante de local Y
            0  - Sair
        """.trimIndent())

        when (readlnOrNull()?.trim()) {
            "1" -> imprimirTabela(Search.queryA())
            "2" -> imprimirTabela(Search.queryB())
            "3" -> {
                println("Locais disponíveis:")
                Search.locais().forEach {
                    println("${it.idLocal} - ${it.escola} | ${it.sala} | ${it.disciplina} (${it.fase})")
                }
                val id = lerInt("ID do local de prova X: ")
                if (!Search.existeLocal(id)) {
                    println("ERRO: Local não existe.")
                } else {
                    imprimirTabela(Search.queryC(id))
                }
            }
            "4" -> imprimirTabela(Search.queryD())
            "5" -> {
                println("Provas da 1ª fase disponíveis:")
                Search.provasPrimeiraFase().forEach { (id, nome) ->
                    println("$id - $nome")
                }
                val id = lerInt("ID da prova X: ")
                if (!Search.existeProva1aFase(id)) {
                    println("ERRO: Prova não existe ou não é da 1ª fase.")
                } else {
                    imprimirTabela(Search.queryE(id))
                }
            }
            "6" -> imprimirTabela(Search.queryF())
            "7" -> {
                println("Disciplinas:")
                Search.disciplinas().forEach { (cod, nome) -> println("$cod - $nome") }
                val cod = lerInt("Código da disciplina X: ")
                if (!Search.existeDisciplina(cod)) {
                    println("ERRO: Disciplina não existe.")
                } else {
                    imprimirTabela(Search.queryG(cod))
                }
            }
            "8" -> imprimirTabela(Search.queryH())
            "9" -> {
                println("Alunos:")
                Search.alunos().forEach { (cc, nome) -> println("$cc - $nome") }
                val cc = lerInt("CC do aluno X: ")
                if (!Search.existeAluno(cc)) {
                    println("ERRO: Aluno não existe.")
                } else {
                    imprimirTabela(Search.queryI(cc))
                }
            }
            "10" -> imprimirTabela(Search.queryJ())
            "11" -> {
                println("Disciplinas:")
                Search.disciplinas().forEach { (cod, nome) -> println("$cod - $nome") }
                val cod = lerInt("Código da disciplina X: ")
                if (!Search.existeDisciplina(cod)) {
                    println("ERRO: Disciplina não existe.")
                } else {
                    imprimirTabela(Search.queryK(cod))
                }
            }
            "12" -> {
                println("Professores:")
                Search.professores().forEach { (cc, nome, _) -> println("$cc - $nome") }
                val cc = lerInt("CC do professor X: ")
                if (!Search.existeProfessor(cc)) {
                    println("ERRO: Professor não existe.")
                } else {
                    println("\nLocais de prova:")
                    Search.locais().forEach {
                        println("${it.idLocal} - ${it.escola} | ${it.sala} | ${it.disciplina} (${it.fase})")
                    }
                    val idLocal = lerInt("ID do local de prova Y: ")
                    if (!Search.existeLocal(idLocal)) {
                        println("ERRO: Local de prova não existe.")
                    } else {
                        println(Search.associarVigilante(cc, idLocal))
                    }
                }
            }
            "0" -> {
                println("A sair...")
                return
            }
            else -> println("Opção inválida.\n")
        }
    }
}