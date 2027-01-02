package com.muffin.admin.auth.domain;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AdminRepository extends JpaRepository<Admin, Long> {

    Optional<Admin> findByLoginId(String loginId);

    boolean existsByLoginId(String loginId);

    boolean existsByIdAndEnabledTrue(Long id);

    List<Admin> findAllByOrderByIdAsc();

    /** 동시에 들어온 로그인 시도의 실패 횟수가 서로 덮어쓰이지 않도록 잠근다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Admin a WHERE a.loginId = :loginId")
    Optional<Admin> findByLoginIdForUpdate(@Param("loginId") String loginId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Admin a WHERE a.id = :id")
    Optional<Admin> findByIdForUpdate(@Param("id") Long id);

    /** 여러 행을 잠글 때 교착이 생기지 않도록 항상 ID 순서로 잠근다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Admin a WHERE a.id IN :ids ORDER BY a.id")
    List<Admin> findAllByIdForUpdate(@Param("ids") Collection<Long> ids);
}
