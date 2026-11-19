package br.com.fuelfinder.identity.application.port.out;

import br.com.fuelfinder.identity.application.model.PasswordResetEmail;

public interface PasswordResetEmailSender {

    void send(PasswordResetEmail email);
}
