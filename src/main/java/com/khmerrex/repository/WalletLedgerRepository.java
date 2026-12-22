package com.khmerrex.repository;

import com.khmerrex.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface WalletLedgerRepository extends JpaRepository<WalletLedger, Long> {}