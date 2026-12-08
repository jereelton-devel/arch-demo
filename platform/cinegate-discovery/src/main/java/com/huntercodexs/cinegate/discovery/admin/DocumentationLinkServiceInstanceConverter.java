package com.huntercodexs.cinegate.discovery.admin;

import de.codecentric.boot.admin.server.cloud.discovery.EurekaServiceInstanceConverter;
import de.codecentric.boot.admin.server.domain.values.Registration;
import org.springframework.cloud.client.ServiceInstance;

import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * The link of each application in the Spring Boot Admin list is the registration "serviceUrl". By default it is the
 * root of the instance (http://ip:port/), which has no mapping in the services (404) and bypasses the router.
 * Here it points to the service documentation (Swagger UI) through the router; services without documentation get no
 * serviceUrl, so the UI shows the health URL instead. The health and management URLs (used by the Admin to read the
 * actuator) are kept as they are.
 */
public class DocumentationLinkServiceInstanceConverter extends EurekaServiceInstanceConverter {

    static final String SERVICE_PLACEHOLDER = "{service}";

    private final String documentationUrl;
    private final Set<String> documentedServices = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    public DocumentationLinkServiceInstanceConverter(String documentationUrl, Collection<String> documentedServices) {
        this.documentationUrl = documentationUrl;
        for (String service : documentedServices) {
            if (service != null && !service.trim().isEmpty()) {
                this.documentedServices.add(service.trim());
            }
        }
    }

    @Override
    public Registration convert(ServiceInstance instance) {
        Registration registration = super.convert(instance);
        return Registration.copyOf(registration).serviceUrl(serviceUrlOf(registration.getName())).build();
    }

    String serviceUrlOf(String serviceName) {
        if (serviceName == null || !documentedServices.contains(serviceName)) {
            return null;
        }
        return documentationUrl.replace(SERVICE_PLACEHOLDER, serviceName.toLowerCase(Locale.ROOT));
    }
}
