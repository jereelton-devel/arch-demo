package com.huntercodexs.archdemo.postalcode.service;

import com.huntercodexs.archdemo.postalcode.client.AddressClient;
import com.huntercodexs.archdemo.postalcode.config.codexsresponser.exception.CodexsResponserException;
import com.huntercodexs.archdemo.postalcode.database.model.AddressEntity;
import com.huntercodexs.archdemo.postalcode.database.repository.AddressRepository;
import com.huntercodexs.archdemo.postalcode.dto.AddressResponseDto;
import com.huntercodexs.archdemo.postalcode.mapper.AddressResponseMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import static com.huntercodexs.archdemo.postalcode.config.codexsresponser.settings.CodexsResponserSettings.codexsResponserExpectedErrors.SERVICE_ERROR_INTERNAL;
import static com.huntercodexs.archdemo.postalcode.config.codexsresponser.settings.CodexsResponserSettings.codexsResponserExpectedErrors.SERVICE_ERROR_NOT_FOUND;

@RefreshScope
@Service
@Slf4j
public class SyncService {

    @Autowired
    AddressClient addressClient;

    @Autowired
    AddressRepository addressRepository;

    /**
     * Postal codes are stored without "-" (see saveAddress): the lookup must use the same format,
     * otherwise "12090-002" never hits the local cache and the address is saved again (duplicates).
     */
    static String normalizePostalCode(String postalCode) {
        return postalCode == null ? null : postalCode.replace("-", "").trim();
    }

    public AddressResponseDto runAddressSync(String postalCode) {

        String cep = normalizePostalCode(postalCode);

        AddressEntity address = addressRepository.findByCep(cep);

        if (address != null && address.getCep() != null && !address.getCep().equals("")) {
            return AddressResponseMapper.mapperFinalResponseDtoByEntity(address);
        }

        ResponseEntity<AddressResponseDto> result = addressClient.addressSearch(cep);

        if (result == null || result.getBody() == null || result.getBody().getCep() == null) {
            throw new CodexsResponserException(SERVICE_ERROR_NOT_FOUND);
        }

        if (!result.getStatusCode().is4xxClientError()) {
            saveAddress(result);
            return result.getBody();
        }

        throw new CodexsResponserException(SERVICE_ERROR_INTERNAL);
    }

    public void saveAddress(ResponseEntity<AddressResponseDto> result) {
        AddressResponseDto body = result.getBody();
        if (body == null || body.getCep() == null) {
            return;
        }
        try {
            AddressEntity addressEntity = new AddressEntity();
            addressEntity.setCep(normalizePostalCode(body.getCep()));
            addressEntity.setLogradouro(body.getLogradouro());
            addressEntity.setComplemento(body.getComplemento());
            addressEntity.setBairro(body.getBairro());
            addressEntity.setLocalidade(body.getLocalidade());
            addressEntity.setUf(body.getUf());
            addressEntity.setIbge(body.getIbge());
            addressEntity.setGia(body.getGia());
            addressEntity.setDdd(body.getDdd());
            addressEntity.setSiafi(body.getSiafi());
            addressRepository.save(addressEntity);
        } catch (RuntimeException re) {
            log.error("saveAddress EXCEPTION: " + re.getMessage());
        }
    }
}
