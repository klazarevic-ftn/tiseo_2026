import { Component, inject, OnInit, signal } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { ButtonModule } from 'primeng/button';
import { MenuModule } from 'primeng/menu';
import { MenuItem } from 'primeng/api';
import { keycloak } from './keycloak';
import { User, type UserProfile } from './services/user';

@Component({
  imports: [RouterOutlet, ButtonModule, MenuModule],
  selector: 'app-root',
  styleUrl: './app.scss',
  templateUrl: './app.html',
})
export class App implements OnInit {
  protected readonly title = signal('fin');

  private userService = inject(User);

  profile = signal<UserProfile | null>(null);
  profileError = signal(false);

  ngOnInit(): void {
    this.userService.getMyProfile().subscribe({
      next: (data) => {
        this.profile.set(data);
      },
      error: () => {
        this.profileError.set(true);
      },
    });
  }

  expandedSections = {
    indeks: true,
    studije: true,
    ispiti: true,
    administracija: true,
    ostalo: true,
  };
  menuItems: MenuItem[] = [
    {
      id: 'indeks',
      label: 'Indeks',
      toggleable: true,
      items: [
        { label: 'Profil', routerLink: '/profil' },
        {
          label: 'Dokumenta',
          routerLink: '/dokumenta',
          visible: keycloak.hasRealmRole('STUDENT'),
        },
        {
          label: 'Finansijska kartica',
          routerLink: '/finansije',
          visible: keycloak.hasRealmRole('STUDENT'),
        },
      ],
    },
    {
      id: 'administracija',
      label: 'Administracija',
      toggleable: true,
      visible: keycloak.hasRealmRole('ADMINISTRATOR'),
      items: [
        {
          label: 'Novi korisnik',
          routerLink: '/administracija/novi-korisnik',
          visible: keycloak.hasRealmRole('ADMINISTRATOR'),
        },
        {
          label: 'Studenti',
          routerLink: '/administracija/studenti',
          visible: keycloak.hasRealmRole('ADMINISTRATOR'),
        },
        {
          label: 'Osoblje',
          routerLink: '/administracija/osoblje',
          visible: keycloak.hasRealmRole('ADMINISTRATOR'),
        },
      ],
    },
    {
      id: 'studije',
      label: 'Studije',
      toggleable: true,
      items: [
        {
          label: 'Raspored nastave',
          routerLink: '/raspored-i-realizacija',
          visible: keycloak.hasRealmRole('STUDENT'),
        },
        {
          label: 'Položeni predmeti',
          routerLink: '/ispiti/polozeni',
          visible: keycloak.hasRealmRole('STUDENT'),
        },
        {
          label: 'Nepoloženi predmeti',
          routerLink: '/ispiti/nepolozeni',
          visible: keycloak.hasRealmRole('STUDENT'),
        },
        {
          label: 'Moji predmeti',
          routerLink: '/studije/moji-predmeti',
          visible: keycloak.hasRealmRole('STAFF'),
        },
        {
          label: 'Studijski programi i predmeti',
          routerLink: '/studije',
          visible: keycloak.hasRealmRole('ADMINISTRATOR'),
        },
        {
          label: 'Raspored nastave',
          routerLink: '/raspored-i-realizacija',
          visible: keycloak.hasRealmRole('ADMINISTRATOR'),
        },
      ],
    },
    {
      id: 'ispiti',
      label: 'Ispiti',
      toggleable: true,
      items: [
        {
          label: 'Prijava ispita',
          routerLink: '/ispiti/prijava',
          visible: keycloak.hasRealmRole('STUDENT'),
        },
        {
          label: 'Prijavljeni ispiti',
          routerLink: '/ispiti/prijavljeni',
          visible: keycloak.hasRealmRole('STUDENT'),
        },
        {
          label: 'Raspored ispita',
          routerLink: '/administracija/raspored-ispita',
          visible: keycloak.hasRealmRole('ADMINISTRATOR'),
        },
      ],
    },
    {
      id: 'ostalo',
      label: 'Ostali servisi',
      toggleable: true,
      items: [
        {
          label: 'Promeni lozinku',
          command: () => {
            void keycloak.login({
              action: 'UPDATE_PASSWORD',
              redirectUri: `${window.location.origin}/profil`,
            });
          },
        },
      ],
    },
  ];

  logout(): void {
    void keycloak.logout({
      redirectUri: window.location.origin,
    });
  }
}
