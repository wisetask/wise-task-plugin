package ru.leti.wise.task.plugin.repository;

import io.micrometer.observation.annotation.Observed;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ru.leti.wise.task.plugin.domain.ForbiddenWords;

@Observed
@Repository
public interface ForbiddenWordsRepository extends JpaRepository<ForbiddenWords, Long> {
    @Query(value = """
            SELECT EXISTS (
                SELECT 1
                FROM forbidden_words fw
                WHERE :text ILIKE '%' || fw.word || '%'
            )
            """, nativeQuery = true)
    boolean doesMatchAnyWord(@Param("text") String text);
}