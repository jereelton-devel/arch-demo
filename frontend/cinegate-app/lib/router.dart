import 'package:go_router/go_router.dart';

import 'domain/storefront.dart';
import 'session/session.dart';
import 'ui/screens/account_email_screens.dart';
import 'ui/screens/account_password_screens.dart';
import 'ui/screens/cinemas_screen.dart';
import 'ui/screens/cities_screen.dart';
import 'ui/screens/home_screen.dart';
import 'ui/screens/login_screen.dart';
import 'ui/screens/movie_screen.dart';
import 'ui/screens/order_screen.dart';
import 'ui/screens/orders_screen.dart';
import 'ui/screens/prices_screen.dart';
import 'ui/screens/profile_screen.dart';
import 'ui/screens/showtime_screen.dart';
import 'ui/screens/sign_up_screen.dart';

/// Routes of the app (navigable URLs, also the link of the verification e-mail). Pages of the customer data ask for
/// the login first and come back after it.
GoRouter buildRouter(Session session, {String initialLocation = '/'}) => GoRouter(
      initialLocation: initialLocation,
      refreshListenable: session,
      redirect: (context, state) {
        final path = state.uri.path;
        final private = path.startsWith('/orders') || path == '/profile';
        if (private && !session.isLoggedIn) {
          return '/login?from=${Uri.encodeComponent(state.uri.toString())}';
        }
        return null;
      },
      routes: [
        /*showcase (spec 036): ?page= is the page of the list (R9)*/
        GoRoute(path: '/', builder: (context, state) => HomeScreen(page: pageOf(state.uri))),
        GoRoute(
          path: '/movies/:slug',
          builder: (context, state) => MovieScreen(slug: state.pathParameters['slug']!, page: pageOf(state.uri)),
        ),
        GoRoute(path: '/cinemas', builder: (context, state) => CinemasScreen(page: pageOf(state.uri))),
        GoRoute(
          path: '/cinemas/:partnerId',
          builder: (context, state) =>
              CinemaScreen(partnerId: state.pathParameters['partnerId']!, page: pageOf(state.uri)),
        ),
        GoRoute(path: '/cities', builder: (context, state) => CitiesScreen(page: pageOf(state.uri))),
        GoRoute(path: '/prices', builder: (context, state) => PricesScreen(page: pageOf(state.uri))),
        GoRoute(
          path: '/partners/:partnerId/showtimes/:showtimeId',
          builder: (context, state) => ShowtimeScreen(
            partnerId: state.pathParameters['partnerId']!,
            showtimeId: state.pathParameters['showtimeId']!,
            initialSeats: (state.uri.queryParameters['seats'] ?? '').split(',').where((s) => s.isNotEmpty).toList(),
          ),
        ),
        GoRoute(path: '/orders', builder: (context, state) => OrdersScreen(page: pageOf(state.uri))),
        GoRoute(
          path: '/orders/:orderId',
          builder: (context, state) => OrderScreen(orderId: state.pathParameters['orderId']!),
        ),
        GoRoute(
          path: '/login',
          builder: (context, state) => LoginScreen(from: state.uri.queryParameters['from']),
        ),
        GoRoute(path: '/sign-up', builder: (context, state) => const SignUpScreen()),
        GoRoute(
          path: '/account/check-email',
          builder: (context, state) => CheckEmailScreen(email: state.uri.queryParameters['email'] ?? ''),
        ),
        GoRoute(
          path: '/account/verify',
          builder: (context, state) => VerifyEmailScreen(token: state.uri.queryParameters['token'] ?? ''),
        ),
        /*spec 017: links of the password reset and of the new e-mail (also typed codes, token empty)*/
        GoRoute(
          path: '/account/forgot-password',
          builder: (context, state) => ForgotPasswordScreen(email: state.uri.queryParameters['email']),
        ),
        GoRoute(
          path: '/account/reset-password',
          builder: (context, state) => ResetPasswordScreen(token: state.uri.queryParameters['token'] ?? ''),
        ),
        GoRoute(
          path: '/account/confirm-email',
          builder: (context, state) => ConfirmEmailScreen(token: state.uri.queryParameters['token'] ?? ''),
        ),
        GoRoute(path: '/profile', builder: (context, state) => const ProfileScreen()),
        /*spec 041: where an expired or unknown short link (/s/{code} of the ROUTER) goes*/
        GoRoute(path: '/link-expired', builder: (context, state) => const LinkExpiredScreen()),
      ],
    );
