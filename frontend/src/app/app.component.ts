import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Produit } from './produit';
import { ProduitService } from './produit.service';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css'
})
export class AppComponent implements OnInit {
  private readonly service = inject(ProduitService);

  produits: Produit[] = [];
  form: Produit = this.vide();
  editionId: number | null = null;
  valeurStock = 0;
  erreur = '';
  succes = '';
  chargement = true;

  recherche = '';
  categorieFiltre = '';
  readonly seuilStockFaible = 10;

  private succesTimer: ReturnType<typeof setTimeout> | null = null;

  ngOnInit(): void { this.charger(); }

  vide(): Produit { return { nom: '', categorie: '', prix: 0, quantite: 0 }; }

  charger(): void {
    this.service.getAll().subscribe({
      next: data => { this.produits = data; this.erreur = ''; this.chargement = false; },
      error: () => { this.erreur = 'Backend injoignable (verifier le conteneur Spring Boot)'; this.chargement = false; }
    });
    this.service.valeurStock().subscribe({ next: v => this.valeurStock = v.valeurStock, error: () => {} });
  }

  get categories(): string[] {
    return [...new Set(this.produits.map(p => (p.categorie || '').trim()).filter(c => c.length > 0))]
      .sort((a, b) => a.localeCompare(b));
  }

  get produitsFiltres(): Produit[] {
    const q = this.recherche.trim().toLowerCase();
    return this.produits.filter(p => {
      const okCat = !this.categorieFiltre || (p.categorie || '').trim() === this.categorieFiltre;
      const okTexte = !q || (p.nom || '').toLowerCase().includes(q) || (p.categorie || '').toLowerCase().includes(q);
      return okCat && okTexte;
    });
  }

  get filtreActif(): boolean { return !!this.recherche.trim() || !!this.categorieFiltre; }

  get quantiteTotale(): number { return this.produits.reduce((s, p) => s + (Number(p.quantite) || 0), 0); }

  get nbStockFaible(): number { return this.produits.filter(p => this.stockFaible(p)).length; }

  stockFaible(p: Produit): boolean { return Number(p.quantite) <= this.seuilStockFaible; }

  couleurCategorie(c: string): string {
    const palette = ['badge-teal', 'badge-blue', 'badge-violet', 'badge-amber', 'badge-rose', 'badge-slate'];
    const s = (c || '').trim().toLowerCase();
    if (!s) return 'badge-slate';
    let h = 0;
    for (let i = 0; i < s.length; i++) { h = (h * 31 + s.charCodeAt(i)) >>> 0; }
    return palette[h % palette.length];
  }

  reinitialiserFiltres(): void { this.recherche = ''; this.categorieFiltre = ''; }

  enregistrer(): void {
    if (!this.form.nom || !this.form.nom.trim()) {
      this.erreur = 'Le nom du produit est obligatoire';
      return;
    }
    const creation = this.editionId === null;
    const nom = this.form.nom.trim();
    const obs = creation
      ? this.service.add({ ...this.form, nom })
      : this.service.update(this.editionId as number, { ...this.form, nom });
    obs.subscribe({
      next: () => {
        this.annuler();
        this.charger();
        this.afficherSucces(creation ? 'Produit « ' + nom + ' » ajoute avec succes' : 'Produit « ' + nom + ' » modifie avec succes');
      },
      error: () => this.erreur = 'Donnees invalides (nom obligatoire, prix et quantite >= 0)'
    });
  }

  editer(p: Produit): void {
    this.editionId = p.id ?? null;
    this.form = { ...p };
    this.succes = '';
    if (typeof window !== 'undefined') { window.scrollTo({ top: 0, behavior: 'smooth' }); }
  }

  supprimer(p: Produit): void {
    if (p.id !== undefined && confirm('Supprimer le produit « ' + p.nom + ' » ? Cette action est irreversible.')) {
      this.service.delete(p.id).subscribe({
        next: () => {
          if (this.editionId === p.id) { this.annuler(); }
          this.charger();
          this.afficherSucces('Produit « ' + p.nom + ' » supprime');
        },
        error: () => this.erreur = 'Suppression impossible'
      });
    }
  }

  annuler(): void { this.editionId = null; this.form = this.vide(); }

  private afficherSucces(msg: string): void {
    this.succes = msg;
    this.erreur = '';
    if (this.succesTimer) { clearTimeout(this.succesTimer); }
    this.succesTimer = setTimeout(() => this.succes = '', 4000);
  }
}
