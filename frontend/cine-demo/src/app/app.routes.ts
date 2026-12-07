import { Routes } from '@angular/router';
import { apiKeyGuard } from './api/api-key';
import { AdminLayout } from './ui/admin/admin-layout';
import { Charges } from './ui/admin/charges';
import { DemoControls } from './ui/admin/demo-controls';
import { Events } from './ui/admin/events';
import { Login } from './ui/admin/login';
import { ShowtimeDetailPage } from './ui/admin/showtime-detail';
import { Showtimes } from './ui/admin/showtimes';
import { Checkout } from './ui/checkout';
import { Home } from './ui/home';
import { Pix } from './ui/pix';

export const routes: Routes = [
  { path: '', component: Home, title: 'Cine Demo' },
  /*customer area (public): the checkoutUrl of a card charge and the simulated bank app*/
  { path: 'checkout/:chargeId', component: Checkout, title: 'Cine Demo · Pagamento' },
  { path: 'pix', component: Pix, title: 'Cine Demo · PIX' },
  /*back-office of the cinema (X-Api-Key)*/
  { path: 'admin/login', component: Login, title: 'Cine Demo · Back-office' },
  {
    path: 'admin', component: AdminLayout, canActivate: [apiKeyGuard], title: 'Cine Demo · Back-office',
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'showtimes' },
      { path: 'showtimes', component: Showtimes },
      { path: 'showtimes/:id', component: ShowtimeDetailPage },
      { path: 'charges', component: Charges },
      { path: 'events', component: Events },
      { path: 'demo', component: DemoControls },
    ],
  },
  { path: '**', redirectTo: '' },
];
