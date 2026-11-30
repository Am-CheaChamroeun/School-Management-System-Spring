package school_management_system.com.school_management_system.checkin;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class IpAllowlistTest {

    @Test
    void shouldAllowIpInsideSlash24Range() {
        IpAllowlist allowlist = new IpAllowlist("192.168.1.0/24");

        assertThat(allowlist.isAllowed("192.168.1.57")).isTrue();
    }

    @Test
    void shouldRejectIpOutsideSlash24Range() {
        IpAllowlist allowlist = new IpAllowlist("192.168.1.0/24");

        assertThat(allowlist.isAllowed("192.168.2.10")).isFalse();
    }

    @Test
    void shouldAllowExactMatchOnSlash32() {
        IpAllowlist allowlist = new IpAllowlist("203.0.113.5/32");

        assertThat(allowlist.isAllowed("203.0.113.5")).isTrue();
    }

    @Test
    void shouldRejectNearMissOnSlash32() {
        IpAllowlist allowlist = new IpAllowlist("203.0.113.5/32");

        assertThat(allowlist.isAllowed("203.0.113.6")).isFalse();
    }

    @Test
    void shouldDefaultToExactMatchWhenNoPrefixGiven() {
        IpAllowlist allowlist = new IpAllowlist("203.0.113.5");

        assertThat(allowlist.isAllowed("203.0.113.5")).isTrue();
        assertThat(allowlist.isAllowed("203.0.113.6")).isFalse();
    }

    @Test
    void shouldMatchAgainstAnyEntryInACommaSeparatedList() {
        IpAllowlist allowlist = new IpAllowlist("127.0.0.1/32, 192.168.1.0/24");

        assertThat(allowlist.isAllowed("127.0.0.1")).isTrue();
        assertThat(allowlist.isAllowed("192.168.1.200")).isTrue();
        assertThat(allowlist.isAllowed("10.0.0.1")).isFalse();
    }

    @Test
    void shouldMatchIpv6LoopbackOnSlash128() {
        IpAllowlist allowlist = new IpAllowlist("0:0:0:0:0:0:0:1/128");

        assertThat(allowlist.isAllowed("::1")).isTrue();
    }

    @Test
    void shouldRejectIpv6CandidateAgainstIpv4Network() {
        IpAllowlist allowlist = new IpAllowlist("192.168.1.0/24");

        assertThat(allowlist.isAllowed("::1")).isFalse();
    }
}
