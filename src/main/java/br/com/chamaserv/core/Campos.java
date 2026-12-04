package br.com.chamaserv.core;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Leitura e validação de campos vindos do JSON, com as mesmas mensagens (em português)
 * que o Django REST Framework usa. Cada método devolve o valor já limpo, ou null quando
 * o campo é inválido (o erro fica registrado no Validador).
 */
public final class Campos {

    public static final String OBRIGATORIO = "Este campo é obrigatório.";
    public static final String NULO = "Este campo não pode ser nulo.";
    public static final String EM_BRANCO = "Este campo não pode ser em branco.";

    private Campos() {
    }

    public static String maximoCaracteres(int max) {
        return "Certifique-se de que este campo não tenha mais de " + max + " caracteres.";
    }

    public static String minimoCaracteres(int min) {
        return "Certifique-se de que este campo tenha no mínimo " + min + " caracteres.";
    }

    /** Texto com espaços das pontas removidos (o DRF faz isso em todo CharField). */
    public static String texto(Validador v, String campo, Object bruto, int max, boolean permiteVazio) {
        if (bruto == null) {
            v.erro(campo, NULO);
            return null;
        }
        if (!(bruto instanceof String) && !(bruto instanceof Number)) {
            v.erro(campo, "Não é uma string válida.");
            return null;
        }
        String texto = bruto.toString().strip();
        if (texto.isEmpty() && !permiteVazio) {
            v.erro(campo, EM_BRANCO);
            return null;
        }
        if (max > 0 && texto.length() > max) {
            v.erro(campo, maximoCaracteres(max));
            return null;
        }
        return texto;
    }

    /** Inteiro entre min e max. Aceita número ou texto numérico. */
    public static Integer inteiro(Validador v, String campo, Object bruto, int min, int max) {
        Integer valor = null;
        if (bruto instanceof Integer i) {
            valor = i;
        } else if (bruto instanceof Long l && l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) {
            valor = l.intValue();
        } else if (bruto instanceof String s) {
            try {
                valor = Integer.valueOf(s.strip());
            } catch (NumberFormatException e) {
                valor = null;
            }
        }
        if (valor == null) {
            v.erro(campo, "Um número inteiro válido é requerido.");
            return null;
        }
        if (valor < min) {
            v.erro(campo, "Certifique-se de que este valor seja maior ou igual a " + min + ".");
            return null;
        }
        if (valor > max) {
            v.erro(campo, "Certifique-se de que este valor seja menor ou igual a " + max + ".");
            return null;
        }
        return valor;
    }

    public static Boolean booleano(Validador v, String campo, Object bruto) {
        if (bruto instanceof Boolean b) {
            return b;
        }
        if (bruto instanceof String s) {
            String t = s.strip().toLowerCase();
            if (List.of("true", "1", "t", "yes", "y", "on").contains(t)) {
                return true;
            }
            if (List.of("false", "0", "f", "no", "n", "off").contains(t)) {
                return false;
            }
        }
        if (bruto instanceof Number n && (n.intValue() == 0 || n.intValue() == 1)) {
            return n.intValue() == 1;
        }
        v.erro(campo, "Deve ser um valor booleano válido.");
        return null;
    }

    public static LocalDate data(Validador v, String campo, Object bruto) {
        if (bruto instanceof String s) {
            try {
                return LocalDate.parse(s.strip());
            } catch (DateTimeParseException e) {
                // cai na mensagem abaixo
            }
        }
        v.erro(campo, "Formato inválido para data. Use um dos formatos a seguir: YYYY-MM-DD.");
        return null;
    }

    /** Valor que precisa estar entre as opções permitidas (ex.: tipo_usuario). */
    public static String escolha(Validador v, String campo, Object bruto, List<String> opcoes) {
        if (bruto == null) {
            v.erro(campo, NULO);
            return null;
        }
        String valor = bruto.toString();
        if (!opcoes.contains(valor)) {
            v.erro(campo, "\"" + valor + "\" não é um escolha válido.");
            return null;
        }
        return valor;
    }

    /** Decimal com até 10 dígitos e 2 casas (como o preço do serviço). */
    public static BigDecimal decimal(Validador v, String campo, Object bruto, int digitos, int casas) {
        BigDecimal valor;
        try {
            if (bruto instanceof Number || bruto instanceof String) {
                valor = new BigDecimal(bruto.toString().strip());
            } else {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            v.erro(campo, "Um número válido é necessário.");
            return null;
        }
        BigDecimal semZeros = valor.stripTrailingZeros();
        int casasUsadas = Math.max(0, semZeros.scale());
        int inteiros = Math.max(0, semZeros.precision() - semZeros.scale());
        if (semZeros.signum() == 0) {
            casasUsadas = 0;
            inteiros = 0;
        }
        if (casasUsadas > casas) {
            v.erro(campo, "Certifique-se de que não tenha mais de " + casas + " casas decimais.");
            return null;
        }
        if (inteiros + casasUsadas > digitos) {
            v.erro(campo, "Certifique-se de que não tenha mais de " + digitos + " dígitos no total.");
            return null;
        }
        if (inteiros > digitos - casas) {
            v.erro(campo, "Certifique-se de que não tenha mais de " + (digitos - casas)
                    + " dígitos antes do ponto decimal.");
            return null;
        }
        return valor;
    }
}
