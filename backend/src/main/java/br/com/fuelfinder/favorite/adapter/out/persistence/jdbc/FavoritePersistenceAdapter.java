package br.com.fuelfinder.favorite.adapter.out.persistence.jdbc;

import br.com.fuelfinder.favorite.application.port.out.FavoriteRepository;
import br.com.fuelfinder.favorite.domain.model.Favorite;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Repository
public class FavoritePersistenceAdapter implements FavoriteRepository {

    private final JdbcTemplate jdbc;

    public FavoritePersistenceAdapter(JdbcTemplate jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void add(Favorite favorite) {
        jdbc.update(
                """
                INSERT INTO favorite_favorites (user_id, station_id, created_at)
                VALUES (?, ?, ?)
                ON CONFLICT (user_id, station_id) DO NOTHING
                """,
                favorite.userId(),
                favorite.stationId(),
                Timestamp.from(favorite.addedAt())
        );
    }

    @Override
    public void remove(UUID userId, UUID stationId) {
        jdbc.update("DELETE FROM favorite_favorites WHERE user_id = ? AND station_id = ?", userId, stationId);
    }

    @Override
    public List<Favorite> findByUser(UUID userId) {
        return jdbc.query(
                """
                SELECT user_id, station_id, created_at FROM favorite_favorites
                WHERE user_id = ?
                ORDER BY created_at DESC, station_id
                """,
                (rs, rowNum) -> new Favorite(
                        rs.getObject("user_id", UUID.class),
                        rs.getObject("station_id", UUID.class),
                        rs.getTimestamp("created_at").toInstant()
                ),
                userId
        );
    }
}
