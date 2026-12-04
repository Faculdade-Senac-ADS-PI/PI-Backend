package br.com.chamaserv.contratacoes.infraestrutura;

import br.com.chamaserv.contratacoes.dominio.StatusContratacao;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Converte o status entre o enum do domínio e o texto gravado no banco (ex.: "pendente"). */
@Converter(autoApply = true)
public class StatusContratacaoConversor implements AttributeConverter<StatusContratacao, String> {

    @Override
    public String convertToDatabaseColumn(StatusContratacao status) {
        return status == null ? null : status.valor();
    }

    @Override
    public StatusContratacao convertToEntityAttribute(String valor) {
        return valor == null ? null : StatusContratacao.de(valor);
    }
}
