package br.com.chamaserv;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Guarda a arquitetura do módulo de contratações (Clean Architecture): se alguém fizer uma camada
 * depender de outra que não deveria, o build quebra, mesmo que o código compile e os testes passem.
 *
 * <pre>
 *   web ──► aplicacao ──► dominio          infraestrutura ──► aplicacao ──► dominio
 *   (as setas mostram quem pode depender de quem; nunca o contrário)
 * </pre>
 */
@AnalyzeClasses(packages = "br.com.chamaserv", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    /** Outros módulos e utilidades do projeto: o domínio e a aplicação não podem conhecê-los. */
    private static final String[] OUTROS_MODULOS = {
            "br.com.chamaserv.core..", "br.com.chamaserv.usuarios..", "br.com.chamaserv.servicos..",
            "br.com.chamaserv.demo.."};

    @ArchTest
    static final ArchRule dominioNaoConheceFrameworkNemOutrasCamadas = noClasses()
            .that().resideInAPackage("..contratacoes.dominio..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "jakarta..", "com.fasterxml..", "tools.jackson..",
                    "..contratacoes.aplicacao..", "..contratacoes.infraestrutura..", "..contratacoes.web..")
            .orShould().dependOnClassesThat().resideInAnyPackage(OUTROS_MODULOS)
            .because("o domínio é Java puro: só regras de negócio, sem banco, HTTP ou framework");

    @ArchTest
    static final ArchRule aplicacaoNaoConheceFrameworkNemInfraNemWeb = noClasses()
            .that().resideInAPackage("..contratacoes.aplicacao..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "jakarta..", "com.fasterxml..", "tools.jackson..",
                    "..contratacoes.infraestrutura..", "..contratacoes.web..")
            .orShould().dependOnClassesThat().resideInAnyPackage(OUTROS_MODULOS)
            .because("os casos de uso falam com o mundo externo só por interfaces (portas)");

    @ArchTest
    static final ArchRule webNaoConheceAInfraestrutura = noClasses()
            .that().resideInAPackage("..contratacoes.web..")
            .should().dependOnClassesThat().resideInAPackage("..contratacoes.infraestrutura..")
            .because("a web chama os casos de uso; quem implementa as portas é detalhe escondido");

    @ArchTest
    static final ArchRule infraestruturaNaoConheceAWeb = noClasses()
            .that().resideInAPackage("..contratacoes.infraestrutura..")
            .should().dependOnClassesThat().resideInAPackage("..contratacoes.web..")
            .because("a persistência não pode depender de como os dados são exibidos");

    @ArchTest
    static final ArchRule ninguemDeForaUsaOInteriorDeContratacoes = noClasses()
            .that().resideOutsideOfPackage("..contratacoes..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..contratacoes.dominio..", "..contratacoes.aplicacao..", "..contratacoes.infraestrutura..")
            .because("os outros módulos não devem depender das entranhas das contratações");
}
