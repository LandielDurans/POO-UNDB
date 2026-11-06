package br.com.fuelfinder.station.adapter.config;

import br.com.fuelfinder.identity.application.port.in.StationManagerAccountsUseCase;
import br.com.fuelfinder.shared.infrastructure.security.RouteAuthorization;
import br.com.fuelfinder.station.adapter.out.identity.ManagerAccountsAdapter;
import br.com.fuelfinder.station.application.port.in.FindManagedStationUseCase;
import br.com.fuelfinder.station.application.port.in.ManageStationManagerUseCase;
import br.com.fuelfinder.station.application.port.in.ManageStationsUseCase;
import br.com.fuelfinder.station.application.port.in.QueryStationAuditUseCase;
import br.com.fuelfinder.station.application.port.in.QueryStationsUseCase;
import br.com.fuelfinder.station.application.port.out.ManagerAccounts;
import br.com.fuelfinder.station.application.port.out.ManagerAssignmentRepository;
import br.com.fuelfinder.station.application.port.out.StationRepository;
import br.com.fuelfinder.station.application.service.StationAdministrationService;
import br.com.fuelfinder.station.application.service.StationAuditQueryService;
import br.com.fuelfinder.station.application.service.StationManagerService;
import br.com.fuelfinder.station.application.service.StationQueryService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.ZoneId;

@Configuration(proxyBeanMethods = false)
public class StationConfiguration {

    @Bean
    public ManageStationsUseCase manageStationsUseCase(
            StationRepository repository,
            ManagerAssignmentRepository assignments,
            ManagerAccounts accounts,
            PlatformTransactionManager transactionManager,
            Clock clock
    ) {
        return new TransactionalManageStationsUseCase(
                new StationAdministrationService(
                        repository,
                        managerService(repository, assignments, accounts, clock),
                        clock
                ),
                new TransactionTemplate(transactionManager)
        );
    }

    @Bean
    public QueryStationsUseCase queryStationsUseCase(
            StationRepository repository,
            Clock clock,
            @Value("${app.station.timezone}") ZoneId stationZone
    ) {
        return new StationQueryService(repository, clock, stationZone);
    }

    @Bean
    public QueryStationAuditUseCase queryStationAuditUseCase(StationRepository repository) {
        return new StationAuditQueryService(repository);
    }

    @Bean
    public ManagerAccounts managerAccounts(StationManagerAccountsUseCase accounts) {
        return new ManagerAccountsAdapter(accounts);
    }

    @Bean
    public ManageStationManagerUseCase manageStationManagerUseCase(
            StationRepository repository,
            ManagerAssignmentRepository assignments,
            ManagerAccounts accounts,
            PlatformTransactionManager transactionManager,
            Clock clock
    ) {
        return new TransactionalStationManagerUseCase(
                managerService(repository, assignments, accounts, clock),
                new TransactionTemplate(transactionManager)
        );
    }

    @Bean
    public FindManagedStationUseCase findManagedStationUseCase(
            StationRepository repository,
            ManagerAssignmentRepository assignments,
            ManagerAccounts accounts,
            Clock clock
    ) {
        // So a consulta: o servico tambem implementa as
        // operacoes do ADMIN, que exigem transacao.
        return managerService(repository, assignments, accounts, clock)::stationOf;
    }

    /**
     * Visitantes pesquisam e veem postos; proximidade
     * e distancia exigem login (especificacao 2.13).
     * Rotas de admin ficam sob /api/v1/admin/**, e as do
     * gerente, sob /api/v1/manager/**.
     */
    @Bean
    public RouteAuthorization stationRoutes() {
        return routes -> routes
                .requestMatchers("/api/v1/manager/**")
                .hasRole("STATION_MANAGER")
                // Antes de /{id}: "nearby" nao e um id.
                .requestMatchers(HttpMethod.GET, "/api/v1/stations/nearby")
                .authenticated()
                .requestMatchers(
                        HttpMethod.GET,
                        "/api/v1/stations",
                        "/api/v1/stations/{id}"
                )
                .permitAll();
    }

    // Sem estado: cada caso de uso pode ter sua instancia.
    private static StationManagerService managerService(
            StationRepository repository,
            ManagerAssignmentRepository assignments,
            ManagerAccounts accounts,
            Clock clock
    ) {
        return new StationManagerService(repository, assignments, accounts, clock);
    }
}
