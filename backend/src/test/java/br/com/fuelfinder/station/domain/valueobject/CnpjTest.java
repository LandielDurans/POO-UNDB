package br.com.fuelfinder.station.domain.valueobject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class CnpjTest {

    @Test
    void shouldAcceptNumericCnpjWithOrWithoutPunctuation() {
        assertEquals("11222333000181", Cnpj.of("11.222.333/0001-81").value());
        assertEquals("11222333000181", Cnpj.of("11222333000181").value());
    }

    @Test
    void shouldAcceptAlphanumericCnpj() {
        // Exemplo oficial da Receita para o CNPJ alfanumerico.
        Cnpj cnpj = Cnpj.of("12.abc.345/01de-35");

        assertEquals("12ABC34501DE35", cnpj.value());
        assertEquals("12.ABC.345/01DE-35", cnpj.formatted());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "11.222.333/0001-82",   // digito verificador errado
            "12ABC34501DE36",
            "1122233300018",        // 13 caracteres
            "11222333000181X",
            "12ABC34501DEAB",       // verificadores devem ser digitos
            "00000000000000",
            "AAAAAAAAAAAAAA",
            ""
    })
    void shouldRejectInvalidCnpj(String value) {
        assertThrows(IllegalArgumentException.class, () -> Cnpj.of(value));
    }

    @Test
    void shouldRejectNull() {
        assertThrows(NullPointerException.class, () -> Cnpj.of(null));
    }
}
