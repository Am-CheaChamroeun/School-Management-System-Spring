package school_management_system.com.school_management_system.checkin;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Answers "is this IP on the company network" by matching it against a
 * configured list of CIDR blocks (app.checkin.allowed-networks). A plain
 * REST API can only ever trust the request's source IP - a client-reported
 * WiFi name would just be a string anyone could fake - so this is the one
 * enforceable signal check-in/check-out can rely on.
 */
@Component
public class IpAllowlist {

    private final List<CidrBlock> allowedNetworks;

    public IpAllowlist(@Value("${app.checkin.allowed-networks}") String allowedNetworksConfig) {
        this.allowedNetworks = Arrays.stream(allowedNetworksConfig.split(","))
                .map(String::trim)
                .filter(entry -> !entry.isEmpty())
                .map(CidrBlock::parse)
                .toList();
    }

    public boolean isAllowed(String ipAddress) {
        byte[] candidate;
        try {
            candidate = InetAddress.getByName(ipAddress).getAddress();
        } catch (UnknownHostException e) {
            return false;
        }
        return allowedNetworks.stream().anyMatch(network -> network.contains(candidate));
    }

    /**
     * A network address plus a bitmask derived from its prefix length (e.g.
     * "/24" -> the first 3 bytes must match, the 4th is don't-care). Works for
     * both IPv4 (4-byte addresses) and IPv6 (16-byte addresses) since the mask
     * is sized off however many bytes the parsed address actually has.
     */
    private static final class CidrBlock {

        private final byte[] network;
        private final byte[] mask;

        private CidrBlock(byte[] network, byte[] mask) {
            this.network = network;
            this.mask = mask;
        }

        static CidrBlock parse(String cidr) {
            String[] parts = cidr.split("/");
            byte[] networkBytes = toBytes(parts[0]);
            int prefixLength = parts.length == 2
                    ? Integer.parseInt(parts[1])
                    : networkBytes.length * 8;
            return new CidrBlock(networkBytes, buildMask(prefixLength, networkBytes.length));
        }

        boolean contains(byte[] candidate) {
            if (candidate.length != network.length) {
                return false;
            }
            for (int i = 0; i < network.length; i++) {
                if ((candidate[i] & mask[i]) != (network[i] & mask[i])) {
                    return false;
                }
            }
            return true;
        }

        private static byte[] buildMask(int prefixLength, int length) {
            byte[] mask = new byte[length];
            for (int i = 0; i < length; i++) {
                int bitsInThisByte = Math.max(0, Math.min(8, prefixLength - 8 * i));
                mask[i] = (byte) (0xFF << (8 - bitsInThisByte));
            }
            return mask;
        }

        private static byte[] toBytes(String ip) {
            try {
                return InetAddress.getByName(ip).getAddress();
            } catch (UnknownHostException e) {
                throw new IllegalArgumentException("Invalid IP address in allowlist: " + ip, e);
            }
        }
    }
}
