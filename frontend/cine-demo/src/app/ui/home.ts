import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TPipe } from '../i18n/i18n';

@Component({
  selector: 'app-home',
  imports: [RouterLink, TPipe],
  template: `
    <section class="page">
      <h1>{{ 'home.title' | t }}</h1>
      <p class="lead">{{ 'home.lead' | t }}</p>
      <div class="grid">
        <div class="card">
          <h2>{{ 'home.customerTitle' | t }}</h2>
          <p>{{ 'home.customerText' | t }}</p>
          <a class="button accent" routerLink="/pix">{{ 'home.pixButton' | t }}</a>
        </div>
        <div class="card">
          <h2>{{ 'home.backOfficeTitle' | t }}</h2>
          <p>{{ 'home.backOfficeText' | t }}</p>
          <a class="button" routerLink="/admin">{{ 'home.backOfficeButton' | t }}</a>
        </div>
      </div>
    </section>`,
})
export class Home {}
