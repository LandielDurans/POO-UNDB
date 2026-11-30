package br.com.fuelfinder.identity.application.port.in;

import br.com.fuelfinder.identity.domain.valueobject.Email;

/**
 * Pedido de recuperacao de senha (2.3).
 *
 * Nao revela se o e-mail tem conta: a resposta e a mesma
 * em todos os casos, e o trabalho roda em segundo plano
 * para o tempo de resposta tambem nao revelar.
 */
public interface RequestPasswordResetUseCase {

    void request(Email email);
}
