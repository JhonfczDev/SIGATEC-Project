package com.sigatec.service;

import com.sigatec.model.Claim;
import com.sigatec.model.ClaimStatus;
import com.sigatec.model.Warranty;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Basic reports: active warranties, warranties about to expires, and pending claims.
  */
public class ReportService {
    private final WarrantyFinder warranties;
    private final ClaimService claims;

    public ReportService(WarrantyFinder warranties, ClaimService claims) {
        this.warranties = warranties;
        this.claims = claims;
    }

    public List<Warranty> activeWarranties(){
        return warranties.listActive();
    }

    public List<Warranty> warrantiesExpiringWithin(int days){
        return warranties.listExpiringWithin(days);
    }

    public List<Claim> pendingClaims(){
        return claims.listPending();
    }

    /**
     * Number of claims in each status, in the order of the enum. Statuses with no claims show 0.
     */
    public Map<ClaimStatus, Long> claimsByStatus(){
        Map<ClaimStatus, Long> counts = new EnumMap<>(ClaimStatus.class);

        for (ClaimStatus status : ClaimStatus.values()){
            counts.put(status, 0L);
        }
        for (Claim claim : claims.listAll()){
            counts.merge(claim.getStatus(), 1L, Long :: sum);
        }
        return counts;
    }
}
