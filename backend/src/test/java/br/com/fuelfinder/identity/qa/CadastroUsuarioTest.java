package br.com.fuelfinder.identity.qa;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import br.com.fuelfinder.identity.application.port.out.UserRepository;
import br.com.fuelfinder.identity.application.port.out.PasswordHasher;
import br.com.fuelfinder.identity.application.service.PasswordPolicy;
import br.com.fuelfinder.identity.application.port.out.LocalRegistrationPersistence;
import br.com.fuelfinder.identity.application.service.RegisterLocalUserService;
import br.com.fuelfinder.identity.application.port.in.RegisterLocalUserCommand;
import br.com.fuelfinder.identity.domain.valueobject.Email;
import br.com.fuelfinder.identity.application.model.PasswordHash;
class CadastroUsuarioTest {
UserRepository userRepository = Mockito.mock(UserRepository.class);
PasswordHasher passwordHasher = Mockito.mock(PasswordHasher.class);
PasswordPolicy passwordPolicy = new PasswordPolicy();
LocalRegistrationPersistence registrationPersistence = Mockito.mock(LocalRegistrationPersistence.class);
RegisterLocalUserService service = new RegisterLocalUserService(userRepository, passwordHasher, passwordPolicy, registrationPersistence, java.time.Clock.systemUTC());
@Test
void deveAceitarCadastroValido() {
RegisterLocalUserCommand command = new RegisterLocalUserCommand(
    "Maria Silva", Email.of("maria@example.com"), "SenhaSegura123");
    Mockito.when(passwordHasher.hash(Mockito.anyString()))
    .thenReturn(new PasswordHash("hash-simulado-123"));
    service.execute(command);
    Mockito.verify(registrationPersistence).register(
    Mockito.any(), Mockito.any());
}
}
