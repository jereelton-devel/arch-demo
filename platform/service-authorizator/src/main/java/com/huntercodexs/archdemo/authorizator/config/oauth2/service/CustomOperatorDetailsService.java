package com.huntercodexs.archdemo.authorizator.config.oauth2.service;

import com.huntercodexs.archdemo.authorizator.config.oauth2.model.OperatorEntity;
import com.huntercodexs.archdemo.authorizator.config.oauth2.repository.OperatorRepository;
import com.huntercodexs.archdemo.authorizator.customer.service.CustomerCredentialService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Loads operators from the database on every call (stateless: safe for concurrent requests).
 * Used by the password grant (via CustomAuthenticationService) and by the refresh_token grant.
 */
@Service
@Slf4j
public class CustomOperatorDetailsService implements UserDetailsService {

	@Autowired
	OperatorRepository operatorRepository;

	@Autowired
	CustomerCredentialService customerCredentialService;

	@Override
	public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {

		/*End customers (spec 015): principal "customer:{userId}", reloaded on refresh_token*/
		if (CustomerCredentialService.isCustomerPrincipal(username)) {
			return customerCredentialService.loadByPrincipal(username);
		}

		OperatorEntity operator = operatorRepository.findByUsername(username);

		if (operator == null || operator.getUsername() == null || operator.getUsername().equals("")) {
			throw new UsernameNotFoundException("Not Found Operator");
		}

		boolean enabled = operator.getStatus() != 0 && operator.getDeleted() != 1;

		return new User(
				operator.getUsername(),
				operator.getPassword() == null ? "" : operator.getPassword(),
				enabled,
				true,
				true,
				true,
				AuthorityUtils.commaSeparatedStringToAuthorityList(operator.getRole() == null ? "" : operator.getRole()));
	}

}
