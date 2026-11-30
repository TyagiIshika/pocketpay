package com.ishika.pocketpay.topup;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface TopupOrderRepository extends JpaRepository<TopupOrder, String> {

    // Gateway same webhook 2 baar bhej de (ya parallel bheje) to bhi order ek hi baar process ho
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from TopupOrder o where o.id = :id")
    Optional<TopupOrder> lockById(@Param("id") String id);
}
