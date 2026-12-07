import 'package:go_router/go_router.dart';

import 'session/session.dart';
import 'ui/screens/account_email_screens.dart';
import 'ui/screens/home_screen.dart';
import 'ui/screens/login_screen.dart';
import 'ui/screens/order_screen.dart';
import 'ui/screens/orders_screen.dart';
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
        GoRoute(path: '/', builder: (context, state) => const HomeScreen()),
        GoRoute(
          path: '/partners/:partnerId/showtimes/:showtimeId',
          builder: (context, state) => ShowtimeScreen(
            partnerId: state.pathParameters['partnerId']!,
            showtimeId: state.pathParameters['showtimeId']!,
            initialSeats: (state.uri.queryParameters['seats'] ?? '').split(',').where((s) => s.isNotEmpty).toList(),
          ),
        ),
        GoRoute(path: '/orders', builder: (context, state) => const OrdersScreen()),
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
        GoRoute(path: '/profile', builder: (context, state) => const ProfileScreen()),
      ],
    );
