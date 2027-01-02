package com.write.api.adapters.out.metadata;

import com.write.api.shared.utils.PublicUrlUtils;
import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.client5.http.SystemDefaultDnsResolver;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * The connection uses the same addresses that were validated here, so the DNS can not answer
 * a public address in the validation and an internal one in the connection (DNS rebinding).
 */
class PublicDnsResolver implements DnsResolver {

    @Override
    public InetAddress[] resolve(String host) throws UnknownHostException {
        InetAddress[] addresses = SystemDefaultDnsResolver.INSTANCE.resolve(host);

        for (InetAddress address : addresses) {
            if (!PublicUrlUtils.isPublic(address)) {
                throw new UnknownHostException(host + " points to an internal address");
            }
        }

        return addresses;
    }

    @Override
    public String resolveCanonicalHostname(String host) throws UnknownHostException {
        return SystemDefaultDnsResolver.INSTANCE.resolveCanonicalHostname(host);
    }
}
