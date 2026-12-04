package com.huntercodexs.archdemo.partnerintegration.connector;

import com.huntercodexs.archdemo.partnerintegration.config.error.ApiError;
import com.huntercodexs.archdemo.partnerintegration.config.error.ApiException;
import com.huntercodexs.archdemo.partnerintegration.database.model.PartnerEntity;
import com.huntercodexs.archdemo.partnerintegration.domain.ConnectorType;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Picks the connector of a partner by its connector type.
 */
@Component
public class PartnerConnectors {

    private final Map<ConnectorType, PartnerConnector> byType = new EnumMap<>(ConnectorType.class);

    public PartnerConnectors(List<PartnerConnector> connectors) {
        connectors.forEach(connector -> byType.put(connector.type(), connector));
    }

    public PartnerConnector of(PartnerEntity partner) {
        PartnerConnector connector = byType.get(partner.getConnectorType());
        if (connector == null) {
            throw new ApiException(ApiError.PARTNER_FAIL, "No connector for " + partner.getConnectorType());
        }
        return connector;
    }
}
