import { Routes } from '@angular/router';
import { sessionGuard } from './api/session';
import { CardPage } from './ui/card';
import { Home } from './ui/home';
import { Login } from './ui/login';
import { Pix } from './ui/pix';
import { Statement } from './ui/statement';

export const routes: Routes = [
  { path: 'login', component: Login, title: 'Banco Demo · Entrar' },
  { path: '', component: Home, canActivate: [sessionGuard], title: 'Banco Demo' },
  { path: 'pix', component: Pix, canActivate: [sessionGuard], title: 'Banco Demo · Pix' },
  { path: 'card', component: CardPage, canActivate: [sessionGuard], title: 'Banco Demo · Cartão' },
  { path: 'statement', component: Statement, canActivate: [sessionGuard], title: 'Banco Demo · Extrato' },
  { path: '**', redirectTo: '' },
];
