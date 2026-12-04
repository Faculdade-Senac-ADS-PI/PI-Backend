package br.com.chamaserv.usuarios;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Regras de senha do Django (AUTH_PASSWORD_VALIDATORS), com as mesmas mensagens:
 * mínimo de 8 caracteres, não ser uma senha comum e não ser só números.
 *
 * (O validador de "parecida com o e-mail/nome" do Django não chega a agir no cadastro,
 * porque o usuário ainda não existe quando a senha é validada. Aqui também não.)
 */
public final class ValidadorSenha {

    public static final int TAMANHO_MINIMO = 8;

    // Lista enxuta das senhas mais usadas (o Django traz 20 mil).
    private static final Set<String> COMUNS = Set.copyOf(List.of(
            // as mais curtas (também barradas pelo tamanho mínimo, mas o Django avisa as duas coisas)
            "12345", "123456", "1234567", "111111", "000000", "654321", "123123", "121212", "112233",
            "666666", "696969", "qwerty", "abc123", "monkey", "dragon", "master", "hello", "login",
            "welcome", "admin", "letmein", "freedom", "shadow", "sunshine", "princess", "football",
            "password", "password1", "password12", "password123", "passw0rd", "p@ssw0rd", "p@ssword",
            "12345678", "123456789", "1234567890", "11111111", "00000000", "87654321", "12341234",
            "123123123", "1q2w3e4r", "1q2w3e4r5t", "qwertyui", "qwerty123", "qwertyuiop", "asdfghjk",
            "asdfghjkl", "zxcvbnm1", "abc12345", "abcd1234", "abcdefgh", "a1b2c3d4", "iloveyou",
            "iloveyou1", "welcome1", "welcome123", "letmein1", "letmein123", "admin123", "administrator",
            "adminadmin", "changeme", "trustno1", "monkey123", "dragon123", "football", "baseball",
            "superman", "batman123", "starwars", "sunshine", "princess", "whatever", "mustang1",
            "master123", "shadow123", "michael1", "jennifer", "computer", "internet", "samsung1",
            "senha123", "senha1234", "senha12345", "senha@123", "minhasenha", "minhasenha1", "mudar123",
            "mudar@123", "brasil123", "brasil2020", "brasil2021", "brasil2022", "brasil2023",
            "brasil2024", "brasil2025", "brasileiro", "flamengo", "flamengo1", "corinthians",
            "palmeiras", "saopaulo1", "gremio123", "cruzeiro1", "vasco1898", "fluminense", "botafogo",
            "santos123", "amorzinho", "meuamor1", "teamo123", "te@mo123", "deus1234", "jesus123",
            "familia1", "gatinho1", "cachorro", "chocolate", "felicidade", "123mudar", "teste123",
            "teste1234", "testando1", "usuario1", "usuario123", "chamaserv", "chamaserv1", "chamaserv123"));

    private ValidadorSenha() {
    }

    /** Devolve as mensagens de erro da senha (lista vazia quando a senha é aceita). */
    public static List<String> validar(String senha) {
        List<String> erros = new ArrayList<>();
        if (senha.length() < TAMANHO_MINIMO) {
            erros.add("Esta senha é muito curta. Ela precisa conter pelo menos " + TAMANHO_MINIMO + " caracteres.");
        }
        if (COMUNS.contains(senha.toLowerCase().strip())) {
            erros.add("Esta senha é muito comum.");
        }
        if (!senha.isEmpty() && senha.chars().allMatch(Character::isDigit)) {
            erros.add("Esta senha é inteiramente numérica.");
        }
        return erros;
    }
}
